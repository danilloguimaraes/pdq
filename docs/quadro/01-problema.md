# 01 Problema

## Pedido original
"Rodar o plugin engenheiro-de-software no PDQ, repositório github.com/danilloguimaraes/pdq.
- Ponto de partida: a especificação do MVP em docs/especificacao.md na branch feature/recomeco-mvp (criada a partir da main). Ela já cobre problema, necessidades e boa parte dos casos de uso; use como entrada desses passos em vez de refazer do zero.
- Tudo da primeira versão (branch develop e branches feature/issue-N) deve ser ignorado; nada dela entra.
- Quadro no repositório, versionado na branch feature/recomeco-mvp.
- Stack: a decidir no papel de arquitetura. Preferência: 'Tenho preferência por linguagem java, e typescript. Mas não é condição.' Postgres já está definido na especificação.
- Commits Conventional Commits pt-BR, 1 linha, --no-verify; sem issue no momento (usar #0); não mexer na main nem na develop.
- As validações do processo são minhas: pare em cada uma para eu aprovar."

Entrada principal: `docs/especificacao.md` (16/12/2026, Danillo). Este artefato resume e organiza o problema que ela descreve. As soluções que ela já traz aparecem aqui como premissas.

## Problema em uma frase
O organizador do futebol de quinta não consegue saber com segurança e sem trabalho manual quem jogou cada quinta e quem pagou o que deve, porque presença e pagamento dependem de uma planilha mantida à mão. Essa planilha está atrasada, tem totais errados e não registra os pagamentos de forma que dê para usar.

## Para quem
- **Organizador do futebol** (hoje o único usuário). Mantém a lista, as presenças e as faltas, cobra e confere os pagamentos.
- **Atletas mensalistas.** Pagam a mensalidade cheia todo mês, mesmo quando faltam. Dependem de uma cobrança correta.
- **Atletas avulsos e convidados.** Pagam por jogo em que estiveram presentes. Não pagam quando faltam ou quando ficam na reserva.
- **Goleiros.** Não pagam. Precisam aparecer na presença sem gerar cobrança.

## Situação atual
- A turma se inscreve numa lista no WhatsApp. A lista tem seções (goleiro fixo, linha, reserva), numeração irregular, anotações livres ("rafael-ata 3", "Alexsandro amigo André") e às vezes um cabeçalho com a data errada.
- Depois do jogo, o organizador passa a lista para a planilha "Pdq - Frequência", aba Histórico. Ele marca X (presente), F (falta) ou "-" por jogador e por quinta. Hoje são 145 jogadores, 127 quintas (23/02/2023 a 21/08/2025), 2.371 X e 16 F.
- Os nomes na planilha não seguem um padrão. Às vezes trazem o convidante e "GK" junto ("JARDEL - GK - AMIGO GUILHERME GK", "PATRICK (CONVIDADO ANDRE ABEL)"). O mesmo local aparece escrito de dois jeitos ("Bora Bola" e "Bora bola").
- O lançamento está atrasado. A coluna de 28/08/2025 está vazia, e a aba Página5 guarda 14 listas coladas, de 28/08 a 27/11/2025, que nunca foram lançadas.
- As fórmulas de total deixam de fora as duas colunas mais recentes. Os totais de presença e falta exibidos não batem com as marcas.
- Os pagamentos chegam por PIX (o extrato hoje é do Inter) ou em dinheiro. O organizador confere tudo à mão. A especificação não diz como os pagamentos são registrados hoje. Como ela manda começar o controle financeiro do zero, sem dívidas nem pagamentos antigos, conclui-se que não existe registro aproveitável (inferência, não confirmada).

## Impacto
- **Tempo:** cada quinta exige transcrever a lista à mão, nome por nome, para a planilha, e casar cada pagamento do extrato com um jogador e um jogo ou mês. O tempo gasto hoje não foi medido.
- **Erro:** os totais da planilha estão errados (as fórmulas ignoram as colunas recentes). Com nomes sem padrão, a mesma pessoa pode aparecer como dois jogadores, ou dois jogadores podem ser confundidos ("Bruno", "Gustavo").
- **Atraso e perda de dado:** 14 quintas (cerca de três meses) ficaram sem lançamento. As quintas depois de 27/11/2025 não aparecem na especificação (ver perguntas).
- **Dinheiro:** sem controle de cobrança e pagamento, não dá para saber quem está devendo mensalidade ou avulso. Mensalidade não cobrada de quem faltou, ou avulso não cobrado de convidado, é dinheiro que deixa de entrar. Cobrar quem já pagou gera desgaste com a turma.
- **Risco:** o controle depende da memória e da disciplina de uma pessoa, numa planilha sem conferência.

## Sinais de sucesso
Metas marcadas como "proposta" não vieram da especificação e precisam da aprovação do Danillo.

- **S-01:** Migração fiel do Histórico. Para cada jogador e cada quinta, o número de presenças e faltas no sistema é igual ao número de X e F na aba. Meta: 100% de igualdade, com 145 jogadores, 127 quintas, 2.371 presenças e 16 faltas, e nenhum jogo criado em semana sem coluna.
- **S-02:** Jogos novos lançados pelo sistema. Meta: todo jogo jogado (no dia de jogo ou em partida avulsa) depois que o sistema entra em uso é registrada por ele. As 14 listas da Página5 (28/08 a 27/11/2025) não entram: da planilha só interessa o Histórico (decisão do Danillo no V1).
- **S-03:** Nada gravado sem conferência. Meta: 100% das listas e das entradas de extrato gravadas só depois da confirmação do organizador.
- **S-04:** Tempo para registrar um jogo, do momento em que cola a lista até confirmar. Hoje: não medido. Meta proposta: até 5 minutos para uma lista típica.
- **S-05:** Nomes reconhecidos sem intervenção na conferência da lista. Hoje: não se aplica. Meta proposta: pelo menos 90% dos nomes de uma lista reconhecidos a partir da quarta quinta lançada pelo sistema.
- **S-06:** Cobranças corretas. Meta: 100% das cobranças seguem a tabela de regras. Mensalista recebe uma cobrança por mês. Avulso de linha presente recebe uma por jogo. Avulso que faltou, goleiros e reservas não recebem cobrança por jogo.
- **S-07:** Extrato sem duplicação. Meta: reenviar o mesmo extrato, ou um período que se sobrepõe, gera 0 pagamentos duplicados.
- **S-08:** Saber quem deve. Hoje: não há como saber. Meta proposta: o organizador vê em uma única tela as cobranças em aberto por jogador.
- **S-09:** A planilha deixa de ser usada. Meta: nenhum lançamento novo na planilha depois que o sistema entra em uso.

## Fora de escopo
- Abas da planilha além do Histórico, inclusive as 14 listas da Página5 (decisão do Danillo no V1).
- Inscrição pelo próprio sistema. A lista continua no WhatsApp.
- Envio de mensagens no WhatsApp.
- Cobrança automática por PIX.
- Dívidas e pagamentos anteriores ao início do uso. O controle financeiro começa do zero.
- Abas Últimas 10 e Últimas 50 da planilha.
- Linhas 2 a 4 e colunas POS, CLASSE, ID, Faltas e total da aba Histórico (ordem, ranking, classe, código e contagens).
- Ranking e classificação dos jogadores (premissa tirada do fato de essas colunas não migrarem).
- Histórico de quem já foi mensalista. Só o tipo atual fica gravado.
- Jogos nas semanas sem coluna no Histórico (ex.: 07/09/2023, 12/10/2023, 28/12/2023).
- Qualquer alteração na planilha durante a migração.
- Uso por outras pessoas além do organizador, e hospedagem fora da estação local.
- Saídas do extrato e despesas do futebol (quadra, churrasco).
- Anotação da lista virando dado do jogador (posição, nível). A anotação fica guardada só como texto.
- Qualquer coisa da primeira versão do produto (branch develop e branches feature/issue-N).

## Premissas
- **A lista do WhatsApp continua sendo a fonte da inscrição** e é colada já na versão final, depois do jogo. Risco: se o organizador quiser lançar antes do jogo e corrigir depois, o fluxo de colar de novo precisa cobrir isso. A especificação já prevê que colar de novo substitui a versão anterior.
- **A estruturação da lista e a leitura do extrato usam um modelo de linguagem (LLM)**, como manda a especificação, sempre com conferência humana antes de gravar. Risco: depender de um serviço externo pago e enviar a ele nomes e dados bancários. A escolha do provedor fica para a arquitetura.
- **O tipo do jogador (mensalista ou avulso) vem sempre do cadastro**, nunca da formatação da lista. Risco baixo, porque a regra está explícita.
- **O sistema roda numa estação local, usado só pelo organizador, com Postgres.** Risco: perder dados se a estação falhar e não houver cópia de segurança.
- **Valores e vencimentos são configuráveis, com data de vigência**, e nenhum fica fixo no código. Os valores atuais da mensalidade e do avulso não constam da especificação. O organizador vai informá-los na configuração.
- **Os pagamentos chegam por PIX, conferidos pelo extrato de qualquer banco, ou em dinheiro marcado à mão.** Risco: extratos de outros bancos com layout muito diferente podem ser lidos com erro. A conferência reduz esse risco.
- **Todos os jogadores do Histórico entram como avulsos.** O organizador marca os mensalistas depois, no cadastro. Risco: cobrança de mensalidade errada se os mensalistas não forem marcados antes da primeira geração.
- **Inferência:** hoje não existe registro de pagamentos que dê para aproveitar. Se existir, a decisão de começar do zero continua valendo, porque foi tomada pelo Danillo.

## Perguntas que bloqueiam
- Nenhuma. A especificação permite seguir.

## Perguntas que não bloqueiam
- **Quintas depois de 27/11/2025.** A especificação cobre lançamentos até 27/11/2025, mas foi escrita em 16/12/2026. Existem listas de dezembro de 2025 em diante para lançar? Premissa: da planilha só entra o Histórico. Quintas posteriores sem lista disponível ficam sem registro, e o organizador pode lançá-las pelo fluxo normal se tiver as listas.
- **Goleiro mensalista.** A tabela de cobrança diz que goleiro nunca paga e que mensalista paga todo mês. Se um goleiro estiver cadastrado como mensalista, qual regra vale? Premissa: a mensalidade segue o tipo do cadastro, e o organizador não cadastra goleiro como mensalista. A regra precisa ficar explícita no passo 2.
- **Quem conta como goleiro para a cobrança.** É a seção da lista naquele jogo (goleiro fixo) ou a posição padrão do cadastro? Premissa: vale a seção da lista no jogo. A posição padrão só serve de sugestão.
- **Quando a mensalidade é gerada.** Automaticamente na virada do mês ou quando o organizador pedir? E a partir de qual mês? Premissa: o organizador gera as mensalidades de um mês de referência, a partir do primeiro mês de uso do sistema. Isso será detalhado nos casos de uso.
- **Lista colada de novo depois de pagamento.** O que acontece se a nova versão tirar um avulso que já pagou? Premissa: a cobrança paga não é apagada e vira uma pendência para o organizador resolver (por exemplo, dispensar ou ligar a outro jogo).
- **Mudança de tipo no meio do mês.** Premissa: a mensalidade de um mês segue o tipo do jogador no momento em que ela é gerada. A partir daí, os jogos são cobrados pelo tipo atual.
- **Dados enviados a serviço externo.** Enviar nomes e extratos bancários a um serviço de LLM fora da máquina é aceitável? Premissa: sim, porque a especificação adota LLM. A arquitetura registra o provedor e os cuidados com os dados.
- **Cópia de segurança.** Premissa: a arquitetura define uma rotina simples de backup do Postgres na estação local.
- **Metas propostas (S-04, S-05, S-08).** Premissa: valem os valores propostos até o Danillo ajustar.

## Respostas do Danillo

## Pendências
- Nenhuma.
