# PDQ: especificação inicial

16/12/2026 · Danillo

## Objetivo

O PDQ substitui a planilha “Pdq - Frequência” por um sistema com banco Postgres para três coisas: controlar a presença dos atletas, os pagamentos dos mensalistas e os pagamentos dos avulsos. Esse é o escopo do MVP.

A lista do WhatsApp continua sendo o lugar onde a turma se inscreve. Depois do jogo, o organizador cola a versão final da lista no sistema, e o sistema registra quem jogou. Os pagamentos são confirmados pelo extrato bancário que o organizador envia. A planilha deixa de ser mantida. O controle de pagamentos começa do zero, sem dívidas ou pagamentos antigos.

- **Fica dentro:** cadastro de jogadores com histórico de mensalista, registro de jogos e presenças, cobranças de mensalidade e avulso, conciliação com o extrato, pagamento em dinheiro marcado à mão, acesso com usuário e senha e importação do Histórico.
- **Fica fora:** inscrição pelo próprio sistema, envio de mensagens no WhatsApp e cobrança automática por PIX.
- **Onde roda:** numa estação local, com o código versionado no GitHub. Por enquanto só o organizador usa.

## Fluxo da lista colada

O organizador cola o texto da lista; uma LLM devolve a lista estruturada; o organizador confere e confirma; só então o sistema grava. Nada é gravado sem a conferência.

1. **Colar.** O organizador abre o jogo da quinta e cola o texto final da lista, como sai do WhatsApp. O texto original fica guardado junto do jogo.
2. **Estruturar.** A LLM separa o texto em seções e devolve, para cada nome: seção (goleiro fixo, linha ou reserva), número na lista, nome como escrito e a anotação que vier junto. Cabeçalho, valor, rodapé e dados do PIX são ignorados.
3. **Casar com o cadastro.** Cada nome é comparado com os nomes e apelidos cadastrados. O tipo do jogador (mensalista ou avulso) vem sempre do cadastro, nunca da formatação do texto: negrito, emoji ou maiúsculas não dizem nada.
4. **Conferir.** A tela mostra a lista estruturada lado a lado com o texto colado, com três situações por nome:
   - **Reconhecido:** casou com um jogador só.
   - **Dúvida:** casou com mais de um (por exemplo, “Bruno” ou “Gustavo”); o organizador escolhe.
   - **Novo:** não casou; o organizador liga a um jogador existente (e o texto vira apelido dele) ou cadastra um novo, com quem convidou, quando a anotação disser. O padrão é cadastrar sempre que possível, inclusive quem aparece uma vez só.
5. **Marcar faltas.** Goleiros fixos e linha entram como presentes. O organizador marca quem estava na lista e não foi (falta, o “F” da planilha). Reservas não jogam: ficam registrados na lista, mas não geram presença nem cobrança.
6. **Confirmar.** O sistema grava as presenças e gera as cobranças de avulso do jogo, conforme as regras de cobrança. Colar de novo para o mesmo jogo substitui a versão anterior, depois de nova conferência.

O que a LLM precisa tratar, tirado das listas já coladas na planilha:

- Numeração com zero (“01 - Naaldi”) ou sem, e espaços sobrando.
- Anotações depois do nome: posição e nível (“rafael-ata 3”, “Eric mei N2”), quem convidou (“Alexsandro amigo André”, “Julio Cesar - Naaldi 2”) e brincadeiras (“Naaldi GK - Kd o churras de confra ADM”). A anotação fica guardada como texto, sem virar dado do jogador.
- Reservas em marcadores (•) e não numerados.
- A data escrita no cabeçalho pode estar errada (há listas de datas diferentes com “05/09”); a data que vale é a do jogo aberto no sistema.

## Regras de cobrança

Valores e vencimento são configuráveis e guardados com data de vigência; nenhum valor fica fixo no código.

| Quem | Quando gera cobrança | Valor | Vencimento |
|---|---|---|---|
| Mensalista | Uma por mês de referência, para quem está como mensalista no cadastro, com valor cheio mesmo se faltar | Mensalidade configurada | Dia configurado |
| Avulso de linha | Uma por jogo em que esteve presente | Valor do avulso configurado | No dia do jogo |
| Avulso que estava na lista e faltou | Nunca | Não paga | — |
| Goleiro | Nunca | Não paga | — |
| Reserva que não jogou | Nunca | Não paga | — |

O avulso paga no dia do jogo, por fora do sistema; o sistema só registra que pagou. Uma cobrança fica paga quando recebe um pagamento vindo do extrato ou marcado à mão como dinheiro.

## Conciliação com o extrato

O organizador envia o extrato do banco (PDF ou imagem); o sistema propõe a quem pertence cada entrada e o organizador confirma.

1. **Enviar.** O organizador envia o PDF ou a imagem do extrato. O arquivo fica guardado.
2. **Ler.** A LLM extrai as entradas do extrato: data, nome de quem pagou, valor e descrição. Saídas são ignoradas. A leitura não depende do formato de um banco: hoje o extrato é do Inter, mas pode vir de qualquer banco. Se uma entrada não trouxer o nome do pagador, a sugestão usa só valor e data.
3. **Sugerir.** Para cada entrada, o sistema procura o jogador pelo nome do pagador (nome cadastrado e nomes de pagador já usados antes) e a cobrança aberta que bate com o valor e a data.
4. **Conferir.** O organizador confirma ou corrige cada sugestão. Uma entrada pode quitar mais de uma cobrança (por exemplo, o jogador pagando também pelo convidado, ou dois meses de uma vez). Entradas que não são do futebol são marcadas como ignoradas.
5. **Confirmar.** O sistema grava os pagamentos ligados à entrada do extrato. Se o pagador tinha um nome diferente do jogador, esse nome passa a ser reconhecido nas próximas vezes. Enviar de novo o mesmo extrato, ou um período que se sobrepõe, não duplica pagamentos.

**Pagamento em dinheiro:** o organizador marca a cobrança como paga em dinheiro, com a data. Esse pagamento não tem entrada de extrato e não passa pela conciliação.

## Modelo de dados

Onze tabelas cobrem acesso, presença, cobrança e extrato. Totais como faltas e presenças são calculados por consulta, não gravados.

| Tabela | Guarda | Campos principais |
|---|---|---|
| usuario | Quem entra no sistema | login, senha (só o hash), ativo |
| jogador | Cada atleta, fixo ou convidado | nome, tipo atual (mensalista ou avulso), posição padrão (goleiro ou linha), convidado por (outro jogador), ativo |
| jogador_apelido | Outros nomes do mesmo atleta, para casar a lista e o extrato | jogador, texto, origem (lista ou extrato) |
| local | Onde o jogo acontece | nome (Bora Bola, Fair Play) |
| jogo | Cada quinta | data, local, texto original da lista, situação (aberto, conferido) |
| presenca | Quem estava na lista de cada jogo | jogo, jogador, seção (goleiro fixo, linha, reserva), número na lista, situação (presente, falta, reserva), anotação |
| configuracao_valor | Valores e vencimento vigentes | tipo (mensalidade ou avulso), valor, dia de vencimento (mensalidade), vigente desde |
| cobranca | O que cada jogador deve | jogador, tipo (mensalidade ou avulso), mês de referência ou jogo, valor, vencimento, situação (aberta, paga, dispensada) |
| extrato | Cada arquivo de extrato enviado | arquivo, período, enviado em |
| extrato_entrada | Cada entrada lida do extrato | extrato, data, nome do pagador, valor, descrição, situação (pendente, conciliada, ignorada) |
| pagamento | Cada valor que quita uma cobrança | cobrança, data, valor, forma (extrato ou dinheiro), entrada do extrato (vazia no dinheiro), observação |

Regras que o modelo segue:

- O tipo do jogador é só o atual; não há histórico de quem foi mensalista. A cobrança de cada mês já guarda se ele pagou como mensalista.
- Cobrança e pagamento são separados para aceitar pagamento parcial, adiantado (vários meses de uma vez) ou uma entrada do extrato que quita mais de uma cobrança.
- A mesma entrada do extrato não é gravada duas vezes: ela é reconhecida por data, valor, pagador e descrição.

## Migração do Histórico

A aba Histórico vira a base inicial: 145 jogadores, 127 quintas (23/02/2023 a 21/08/2025) e as presenças e faltas de cada uma. As abas Últimas 10 e Últimas 50 não são migradas.

O que sai de cada parte da aba (lida em 16/12/2026):

| Parte da aba | O que tem | Vira no sistema |
|---|---|---|
| Linha 1 | Local de cada quinta: Fair Play (103), Bora Bola (24, uma escrita “Bora bola”) | jogo.local |
| Linha 5 | Datas das quintas, da mais nova para a mais antiga | jogo.data |
| Coluna POSICAO | L (119), G (10), vazio (16) | jogador.posição padrão |
| Coluna JOGADORES | Nome em maiúsculas, às vezes com o convidante e “GK” no nome (“JARDEL - GK - AMIGO GUILHERME GK”, “PATRICK (CONVIDADO ANDRE ABEL)”) | jogador.nome, convidado por, posição |
| Células de cada quinta | X (2.371), F (16), “-” (o resto) | X vira presente, F vira falta, “-” não gera registro |
| Linhas 2 a 4 e colunas POS, CLASSE, ID, Faltas e total | Ordem, ranking, classe, código e contagens | Não migram |

Passos:

1. Exportar a aba e carregar jogos, jogadores, presenças e faltas por um script, sem alterar a planilha.
2. Separar nome, convidante e “GK” dos nomes compostos e gerar uma lista para revisão. O texto original do nome vira o primeiro apelido, para as listas antigas casarem.
3. Conferir os totais: para cada jogador e cada quinta, a contagem do sistema tem de bater com a contagem de X e F na aba. As fórmulas de total da planilha deixam de fora as duas colunas mais recentes (28/08, vazia, e 21/08/2025), então a conferência usa as marcas, não as fórmulas.
4. Importar todos como avulsos, já que a coluna CLASSE é ignorada. Quem é mensalista é marcado depois, no cadastro.
5. Lançar o que ficou de fora pelo próprio fluxo de colar: a coluna de 28/08/2025 está vazia, e a aba Página5 tem 14 listas coladas de 28/08 a 27/11/2025 que nunca foram lançadas. É o primeiro teste real do fluxo.

A migração não gera cobranças nem pagamentos: o controle financeiro começa do zero. Algumas semanas não têm coluna (ex.: 07/09/2023, 12/10/2023, 28/12/2023), e a migração não cria jogos nessas datas.
