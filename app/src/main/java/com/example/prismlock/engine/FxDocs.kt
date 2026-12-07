package com.example.prismlock.engine

/**
 * Dicionário do motor ƒx (KustomFormulaEngine + tags do Dynamic). Fonte única da Ajuda do Estúdio.
 * Exemplos com [FxExample.expected] são conferidos pelo motor real em FxDocsTest, com o contexto
 * de [SAMPLE_NOTE]; os demais dependem do aparelho e mostram o valor ao vivo na Ajuda.
 */
object FxDocs {

    class Example(val input: String, val expected: String? = null, val note: String = "")
    class Arg(val name: String, val desc: String, val optional: Boolean = false)
    class Option(val key: String, val desc: String)

    class Entry(
        val id: String,
        val group: String,
        val signature: String,
        val summary: String,
        val args: List<Arg> = emptyList(),
        val optionsTitle: String = "",
        val options: List<Option> = emptyList(),
        val notes: List<String> = emptyList(),
        val examples: List<Example> = emptyList()
    ) {
        /** Texto de busca: nome, assinatura, resumo, opções. Minúsculo, montado uma vez. */
        val haystack: String by lazy {
            buildString {
                append(id).append(' ').append(signature).append(' ').append(summary).append(' ').append(group)
                options.forEach { append(' ').append(it.key).append(' ').append(it.desc) }
                examples.forEach { append(' ').append(it.input) }
            }.lowercase()
        }
    }

    const val SAMPLE_NOTE =
        "Exemplos conferidos com: terça 17/11/2026 18:45:30 · bateria 60% carregando · 24 °C em São Paulo · alarme 20:00 · globais modo = Escuro, cor = #FF7AA7FF."

    val GROUPS = listOf("Sintaxe", "Tempo", "Sistema", "Mídia", "Clima e sol", "Lógica", "Texto", "Matemática", "Cor", "Variáveis", "Tags rápidas", "Receitas")

    val ENTRIES: List<Entry> = listOf(
        // ───────── Sintaxe ─────────
        Entry(
            id = "sintaxe",
            group = "Sintaxe",
            signature = "\$ expressão \$",
            summary = "Tudo entre cifrões é calculado; o resto do texto fica como está. Dá para misturar vários blocos no mesmo texto.",
            notes = listOf(
                "Textos entre aspas: \"assim\". Números e cores (#AARRGGBB) podem ir direto.",
                "Comparação: = (ou ==), !=, <, <=, >, >=. Lógica: & (e), | (ou), ! (não).",
                "Contas: + - * / % e parênteses. Funções podem ir dentro de funções.",
                "Campos ƒx de cor, opacidade, tamanho, posição e visibilidade aceitam a mesma sintaxe."
            ),
            examples = listOf(
                Example("Bateria: \$bi(level)\$%", "Bateria: 60%"),
                Example("\$(2 + 3) * 4\$", "20"),
                Example("\$bi(level) > 50 & bi(charging)\$", "1", "verdadeiro vira 1, falso vira 0")
            )
        ),
        // ───────── Tempo ─────────
        Entry(
            id = "df",
            group = "Tempo",
            signature = "df(padrão)",
            summary = "Data e hora atuais num formato. Atualiza a cada minuto (ou a cada segundo se o padrão tiver segundos).",
            args = listOf(Arg("padrão", "Letras do formato; com : / ou espaço, use aspas: df(\"HH:mm\")")),
            optionsTitle = "Letras mais usadas",
            options = listOf(
                Option("HH · H", "hora 00–23 · 0–23"),
                Option("hh · h", "hora 01–12 · 1–12"),
                Option("mm", "minutos"),
                Option("ss", "segundos (atualiza por segundo)"),
                Option("a", "AM/PM"),
                Option("d · dd", "dia do mês"),
                Option("EEE · EEEE", "dia da semana curto · completo"),
                Option("MMM · MMMM", "mês curto · completo"),
                Option("yyyy", "ano"),
                Option("D", "dia do ano (número)"),
                Option("S", "segundos desde 1970 (para contas)")
            ),
            examples = listOf(
                Example("\$df(\"HH:mm\")\$", "18:45"),
                Example("\$df(\"dd/MM\")\$", "17/11"),
                Example("\$df(D)\$", "321")
            )
        ),
        Entry(
            id = "tf",
            group = "Tempo",
            signature = "tf(alvo, unidade)",
            summary = "Quanto falta até um horário ou data. Sem unidade, escreve por extenso (2h 5m).",
            args = listOf(
                Arg("alvo", "\"HH:mm\" entre aspas (hoje ou amanhã), \"aaaa-mm-dd\" ou data-hora ISO"),
                Arg("unidade", "D, H, M ou S para devolver só o número", optional = true)
            ),
            examples = listOf(
                Example("\$tf(\"20:00\")\$", "1h 14m"),
                Example("\$tf(\"20:00\", M)\$", "74"),
                Example("\$tf(si(alarm))\$", "1h 14m", "tempo até o próximo alarme")
            )
        ),
        // ───────── Sistema ─────────
        Entry(
            id = "bi",
            group = "Sistema",
            signature = "bi(info)",
            summary = "Bateria.",
            options = listOf(
                Option("level", "carga 0–100"),
                Option("charging", "1 se está carregando"),
                Option("status", "Carregando / Descarregando"),
                Option("temp", "temperatura da bateria em °C")
            ),
            examples = listOf(
                Example("\$bi(level)\$", "60"),
                Example("\$if(bi(charging), \"⚡\", \"\")\$", "⚡")
            )
        ),
        Entry(
            id = "si",
            group = "Sistema",
            signature = "si(info)",
            summary = "Estado do aparelho, rede e tela.",
            options = listOf(
                Option("locked", "1 na tela de bloqueio, 0 na tela inicial"),
                Option("wifi · wifilevel", "força do Wi-Fi 0–100 (0 sem Wi-Fi)"),
                Option("wifion", "1 se o Wi-Fi é a rede ativa"),
                Option("online", "1 se há internet"),
                Option("alarm", "próximo alarme (HH:mm) ou --:--"),
                Option("volm", "volume de mídia 0–100"),
                Option("mplaying", "1 se há mídia tocando"),
                Option("ringer", "Normal / Vibrar / Silencioso"),
                Option("steps", "passos de hoje"),
                Option("model · man · brand", "modelo, fabricante e marca"),
                Option("sdk", "versão do Android (API)")
            ),
            examples = listOf(
                Example("\$si(alarm)\$", "20:00"),
                Example("\$if(si(locked), \"#FFFF6B6B\", \"#FF4ADE80\")\$", "#FF4ADE80", "cor de um ponto de status"),
                Example("\$si(wifi)\$", note = "use no componente Sinal (barras)")
            )
        ),
        // ───────── Mídia ─────────
        Entry(
            id = "mi",
            group = "Mídia",
            signature = "mi(info)",
            summary = "Mídia em reprodução.",
            options = listOf(
                Option("state", "PLAYING ou PAUSED"),
                Option("playing", "1 se está tocando")
            ),
            examples = listOf(Example("\$mi(state)\$", "PLAYING"))
        ),
        // ───────── Clima e sol ─────────
        Entry(
            id = "wi",
            group = "Clima e sol",
            signature = "wi(info)",
            summary = "Clima da cidade definida em Dados › Local do clima.",
            options = listOf(
                Option("temp", "temperatura em °C"),
                Option("cond", "condição em texto"),
                Option("code", "código numérico da condição"),
                Option("city", "nome da cidade"),
                Option("isday", "1 durante o dia")
            ),
            examples = listOf(
                Example("\$wi(temp)\$°", "24°"),
                Example("\$wi(city)\$", "São Paulo")
            )
        ),
        Entry(
            id = "ai",
            group = "Clima e sol",
            signature = "ai(info)",
            summary = "Sol, lua e estação.",
            options = listOf(
                Option("isday", "1 durante o dia"),
                Option("season", "estação do ano (hemisfério sul)"),
                Option("mphase", "fase da lua 0–100")
            ),
            examples = listOf(Example("\$ai(season)\$", "Primavera"))
        ),
        // ───────── Lógica ─────────
        Entry(
            id = "if",
            group = "Lógica",
            signature = "if(condição, então, senão)",
            summary = "Escolhe um valor. Aceita vários pares: if(c1, v1, c2, v2, …, senão).",
            args = listOf(
                Arg("condição", "comparação ou valor (0, vazio e \"false\" contam como falso)"),
                Arg("então", "valor se verdadeiro"),
                Arg("senão", "valor se nenhuma condição valer", optional = true)
            ),
            examples = listOf(
                Example("\$if(bi(level) < 20, \"Baixa\", \"OK\")\$", "OK"),
                Example("\$if(df(H) < 12, \"Bom dia\", df(H) < 18, \"Boa tarde\", \"Boa noite\")\$", "Boa noite")
            )
        ),
        Entry(
            id = "fl",
            group = "Lógica",
            signature = "fl(início, fim, passo, corpo, separador)",
            summary = "Repete o corpo com i indo de início a fim (até 64 vezes).",
            args = listOf(
                Arg("início · fim · passo", "números inteiros"),
                Arg("corpo", "expressão entre aspas; use i"),
                Arg("separador", "texto entre repetições", optional = true)
            ),
            examples = listOf(Example("\$fl(1, 5, 1, \"i\", \"-\")\$", "1-2-3-4-5"))
        ),
        // ───────── Texto ─────────
        Entry(
            id = "tc",
            group = "Texto",
            signature = "tc(modo, texto, …)",
            summary = "Transforma texto.",
            options = listOf(
                Option("up · low · cap", "maiúsculas · minúsculas · Primeira Maiúscula"),
                Option("len", "quantidade de letras"),
                Option("cut, n", "corta em n letras"),
                Option("ell, n", "corta em n letras com …"),
                Option("split, sep, i", "pedaço i (a partir de 0) separado por sep"),
                Option("lpad · rpad, n, c", "completa até n letras com c"),
                Option("reg, padrão, troca", "substitui por expressão regular"),
                Option("count, trecho", "quantas vezes o trecho aparece")
            ),
            examples = listOf(
                Example("\$tc(up, wi(city))\$", "SÃO PAULO"),
                Example("\$tc(lpad, bi(level), 3, \"0\")\$", "060"),
                Example("\$tc(split, \"a,b,c\", \",\", 1)\$", "b")
            )
        ),
        // ───────── Matemática ─────────
        Entry(
            id = "mu",
            group = "Matemática",
            signature = "mu(op, número, …)",
            summary = "Funções matemáticas.",
            options = listOf(
                Option("min · max", "menor · maior dos números"),
                Option("abs · round · floor · ceil", "absoluto · arredonda · para baixo · para cima"),
                Option("pow, b, e · sqrt", "potência · raiz quadrada"),
                Option("sin · cos", "seno · cosseno em graus"),
                Option("clamp, v, min, max", "limita v entre min e max"),
                Option("rnd, min, max", "número aleatório")
            ),
            examples = listOf(
                Example("\$mu(max, 3, 9, 4)\$", "9"),
                Example("\$mu(clamp, bi(level) * 2, 0, 100)\$", "100")
            )
        ),
        // ───────── Cor ─────────
        Entry(
            id = "ce",
            group = "Cor",
            signature = "ce(cor, op, …)",
            summary = "Ajusta cores no formato #AARRGGBB.",
            options = listOf(
                Option("alpha, %", "mesma cor com opacidade %"),
                Option("mix, cor2, %", "mistura com cor2"),
                Option("contrast", "preto ou branco, o que contrastar"),
                Option("lum", "luminosidade 0–100")
            ),
            examples = listOf(
                Example("\$ce(\"#FFFF0000\", alpha, 50)\$", "#80FF0000"),
                Example("\$ce(\"#FFFFFFFF\", contrast)\$", "#FF000000")
            )
        ),
        // ───────── Variáveis ─────────
        Entry(
            id = "gv",
            group = "Variáveis",
            signature = "gv(nome, padrão)",
            summary = "Valor de uma global do projeto (aba Globais). Globais com ƒx são calculadas na hora.",
            args = listOf(
                Arg("nome", "nome da global"),
                Arg("padrão", "valor se ela não existir", optional = true)
            ),
            examples = listOf(
                Example("\$gv(modo)\$", "Escuro"),
                Example("\$gv(inexistente, \"padrão\")\$", "padrão")
            )
        ),
        // ───────── Tags rápidas ─────────
        Entry(
            id = "tags",
            group = "Tags rápidas",
            signature = "{tag}",
            summary = "Atalhos curtos entre chaves. Qualquer padrão de data também vale: {HH}, {mm}, {EEEE}.",
            options = listOf(
                Option("{HH} {mm} {EEE} …", "data e hora"),
                Option("{bat}", "bateria"),
                Option("{charging}", "⚡ quando carregando"),
                Option("{temp} {cond} {city}", "clima"),
                Option("{alarm} {steps} {wifi}", "alarme, passos, Wi-Fi"),
                Option("{dayprog}", "progresso do dia 0–100"),
                Option("{nome_da_global}", "valor de uma global"),
                Option("{=conta}", "conta com bat, temp, h, m, s, wifi…"),
                Option("_UPPER · _LOWER", "no fim da tag muda a caixa: {EEEE_UPPER}")
            ),
            examples = listOf(
                Example("{HH}:{mm}", "18:45"),
                Example("{bat}%", "60%")
            )
        ),
        // ───────── Receitas ─────────
        Entry(
            id = "receita_hora",
            group = "Receitas",
            signature = "Relógio",
            summary = "Hora e minutos; troque HH por h para 12 horas.",
            examples = listOf(
                Example("\$df(\"HH:mm\")\$", "18:45"),
                Example("\$df(\"h:mm\")\$ \$tc(low, df(\"a\"))\$", note = "12 horas com am/pm minúsculo")
            )
        ),
        Entry(
            id = "receita_data",
            group = "Receitas",
            signature = "Data por extenso e abreviada",
            summary = "Nomes de dia e mês sem o ponto do abreviado nem o \"-feira\".",
            notes = listOf("tc(split, texto, separador, i) corta no separador e devolve o pedaço i (começa em 0)."),
            examples = listOf(
                Example("\$df(\"EEEE, d 'de' MMMM\")\$", note = "terça-feira, 17 de novembro"),
                Example("\$tc(split, df(\"MMM\"), \".\", 0)\$", note = "mês abreviado sem ponto: nov"),
                Example("\$tc(split, df(\"EEEE\"), \"-\", 0)\$", note = "dia sem \"-feira\": terça"),
                Example("\$tc(cap, tc(split, df(\"EEEE\"), \"-\", 0))\$", note = "com inicial maiúscula: Terça"),
                Example("\$tc(up, tc(split, df(\"EEE\"), \".\", 0))\$ \$df(\"dd\")\$", note = "TER 17")
            )
        ),
        Entry(
            id = "receita_saudacao",
            group = "Receitas",
            signature = "Saudação por horário",
            summary = "if com várias condições: a primeira verdadeira vence; o último valor é o padrão.",
            examples = listOf(
                Example("\$if(df(\"H\") < 12, \"Bom dia\", df(\"H\") < 18, \"Boa tarde\", \"Boa noite\")\$", "Boa noite")
            )
        ),
        Entry(
            id = "receita_bateria",
            group = "Receitas",
            signature = "Bateria e cor de alerta",
            summary = "Nível com raio ao carregar; a segunda fórmula vai no ƒx de Cor para ficar vermelho abaixo de 20%.",
            examples = listOf(
                Example("\$bi(level)\$%\$if(bi(charging), \" ⚡\", \"\")\$", "60% ⚡"),
                Example("\$if(bi(level) < 20, \"#FFFF5A5A\", \"#FFFFFFFF\")\$", "#FFFFFFFF")
            )
        ),
        Entry(
            id = "receita_musica",
            group = "Receitas",
            signature = "Música tocando",
            summary = "Texto que muda quando há mídia em reprodução; use no campo Visível quando para esconder o item parado.",
            examples = listOf(
                Example("\$if(mi(playing), \"Tocando agora\", \"Nada tocando\")\$", "Tocando agora")
            )
        ),
        Entry(
            id = "receita_clima",
            group = "Receitas",
            signature = "Clima resumido",
            summary = "Temperatura e cidade definida em Dados › Local do clima.",
            examples = listOf(
                Example("\$wi(temp)\$° em \$wi(city)\$", "24° em São Paulo")
            )
        )
    )

    fun search(query: String, group: String?): List<Entry> {
        val q = query.trim().lowercase()
        return ENTRIES.filter { e ->
            (group == null || e.group == group) && (q.isEmpty() || q in e.haystack)
        }
    }
}
