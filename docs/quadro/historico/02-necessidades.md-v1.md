# 02 Necessidades

Entrada principal: `docs/especificacao.md` (16/12/2026, Danillo) e `docs/quadro/01-problema.md`. Este artefato organiza o que a especificação já define. Onde ela não diz, a regra aparece como premissa, marcada como tal, com a premissa de `01-problema.md` mantida.

## Atores
| Ator | Quem é | O que espera |
|---|---|---|
| Organizador | Único usuário do sistema. Mantém jogadores, jogos, presenças, cobranças e pagamentos. | Registrar cada quinta e conferir os pagamentos com pouco trabalho, sem gravar nada que ele não conferiu, e saber quem deve. |
| Atleta mensalista | Jogador marcado como mensalista no cadastro. Não usa o sistema. | Uma cobrança por mês, com valor cheio mesmo quando falta. Não ser cobrado de novo pelo que já pagou. |
| Atleta avulso ou convidado | Jogador marcado como avulso no cadastro, fixo ou trazido por outro. Não usa o sistema. | Ser cobrado só pelos jogos em que jogou na linha. Não pagar falta nem reserva. |
| Goleiro | Jogador na seção goleiro fixo da lista. Não usa o sistema. | Aparecer na presença sem gerar cobrança. |
| Serviço de LLM (sistema externo) | Modelo de linguagem que estrutura a lista e lê o extrato. Provedor fica para a arquitetura. | Receber o texto da lista ou o arquivo do extrato e devolver dados estruturados. |
| Extrato bancário (fonte externa) | PDF ou imagem de extrato de qualquer banco (hoje Inter), enviado pelo organizador. | Ser lido sem depender do layout de um banco. |
| Planilha "Pdq - Frequência" (fonte da migração) | Abas Histórico e Página5, exportadas uma vez. | Ser lida sem alteração. |

## Necessidades
| Id | Ator | Necessidade | Liga ao problema por | Prioridade |
|---|---|---|---|---|
| N-01 | Organizador | Entrar no sistema com usuário e senha. Sem login, nada fica visível nem alterável. | Risco (dados pessoais e financeiros numa estação) | essencial |
| N-02 | Organizador | Cadastrar e manter jogadores: nome, tipo atual (mensalista ou avulso), posição padrão (goleiro ou linha), quem convidou, ativo ou inativo. | S-05, S-06 | essencial |
| N-03 | Organizador | Manter os apelidos de cada jogador (outros nomes vindos da lista ou do extrato), para que o mesmo atleta não vire dois cadastros. | S-05, Impacto: Erro | essencial |
| N-04 | Organizador | Abrir o jogo de uma quinta com data e local. A data que vale é a do jogo aberto, nunca a do cabeçalho da lista. | S-02, S-04 | essencial |
| N-05 | Organizador | Colar o texto final da lista do WhatsApp e receber a lista estruturada: seção (goleiro fixo, linha, reserva), número, nome como escrito e anotação. Cabeçalho, valor, rodapé e dados do PIX ficam de fora. O texto original fica guardado com o jogo. | S-04, Impacto: Tempo | essencial |
| N-06 | Organizador | Ver cada nome da lista classificado como reconhecido, dúvida ou novo, ao lado do texto colado. Na dúvida, escolher o jogador. No novo, ligar a um jogador existente (o texto vira apelido) ou cadastrar um novo, com o convidante quando a anotação disser. | S-04, S-05 | essencial |
| N-07 | Organizador | Marcar como falta quem estava na lista e não foi. Goleiro fixo e linha entram como presentes. Reservas ficam registrados, sem presença e sem cobrança. | S-01, S-06 | essencial |
| N-08 | Organizador | Só gravar presenças e cobranças depois de confirmar a conferência. Se o serviço de LLM falhar ou a conferência for abandonada, nada é gravado. | S-03 | essencial |
| N-09 | Organizador | Colar de novo a lista de um jogo já conferido e substituir a versão anterior, depois de nova conferência, sem perder pagamentos já registrados (regra em Restrições, item "Lista colada de novo"). | S-03, S-06 | essencial |
| N-10 | Organizador | Configurar valor da mensalidade, valor do avulso e dia de vencimento da mensalidade, com data de vigência. Nenhum valor fixo no código. | S-06 | essencial |
| N-11 | Organizador | Gerar as mensalidades de um mês de referência para os mensalistas, uma por jogador e por mês, sem duplicar se gerar de novo. | S-06, Impacto: Dinheiro | essencial |
| N-12 | Organizador | Ter a cobrança de avulso gerada ao confirmar o jogo, uma por avulso de linha presente, com vencimento no dia do jogo. | S-06, Impacto: Dinheiro | essencial |
| N-13 | Organizador | Marcar uma cobrança como paga em dinheiro, com data, sem passar pelo extrato. | S-08 | essencial |
| N-14 | Organizador | Enviar o extrato (PDF ou imagem) de qualquer banco, ter o arquivo guardado e receber as entradas lidas: data, nome do pagador, valor e descrição. Saídas ficam de fora. | S-07, Impacto: Tempo | essencial |
| N-15 | Organizador | Receber, para cada entrada, a sugestão de jogador (pelo nome e pelos nomes de pagador já usados) e de cobrança aberta (por valor e data). Confirmar, corrigir ou marcar como ignorada. Sem nome do pagador, a sugestão usa valor e data. | S-03, S-08 | essencial |
| N-16 | Organizador | Usar uma entrada do extrato para quitar mais de uma cobrança (convidado, vários meses) e registrar pagamento parcial ou adiantado. | S-08, Impacto: Dinheiro | essencial |
| N-17 | Organizador | Reenviar o mesmo extrato, ou um período que se sobrepõe, sem duplicar entradas nem pagamentos. | S-07 | essencial |
| N-18 | Organizador | Que o nome do pagador, quando diferente do jogador, passe a ser reconhecido nas próximas conciliações. | S-05, Impacto: Tempo | importante |
| N-19 | Organizador | Ver numa única tela as cobranças em aberto por jogador, com tipo, referência (mês ou jogo), valor e vencimento. | S-08, Impacto: Dinheiro | essencial |
| N-20 | Organizador | Dispensar uma cobrança, com motivo, sem apagá-la. | S-06, Impacto: Dinheiro | importante |
| N-21 | Organizador | Consultar presenças e faltas por jogador e por jogo, com totais calculados das marcas e não gravados. | S-01, S-09 | essencial |
| N-22 | Organizador | Migrar a aba Histórico (145 jogadores, 127 quintas, 2.371 presenças, 16 faltas) por script, sem alterar a planilha, sem criar jogo em semana sem coluna e sem gerar cobrança nem pagamento. | S-01 | essencial |
| N-23 | Organizador | Revisar, antes de gravar, a separação de nome, convidante e "GK" dos nomes compostos do Histórico. O texto original vira o primeiro apelido. | S-01, S-05 | essencial |
| N-24 | Organizador | Conferir a migração por relatório: para cada jogador e cada quinta, contagem no sistema igual à contagem de X e F na aba, e não às fórmulas. | S-01 | essencial |
| N-25 | Organizador | Lançar as 14 listas da Página5 (28/08 a 27/11/2025) pelo fluxo normal de colar a lista, sem gerar cobrança para jogos anteriores ao início do controle financeiro (ver Premissas). | S-02 | essencial |
| N-26 | Organizador | Cadastrar locais com nome único, para que "Bora Bola" e "Bora bola" sejam um só. | S-01, Impacto: Erro | importante |
| N-27 | Organizador | Ver as pendências criadas quando uma lista colada de novo afeta cobrança já paga, e resolvê-las (dispensar ou ligar o pagamento a outra cobrança). | S-06, Impacto: Dinheiro | importante |
| N-28 | Atleta mensalista | Receber uma única cobrança de mensalidade por mês de referência, com valor cheio mesmo se faltar, e nenhuma cobrança por jogo. | S-06, Impacto: Dinheiro | essencial |
| N-29 | Atleta avulso ou convidado | Ser cobrado só por jogo em que esteve presente na linha. Falta e reserva não geram cobrança. | S-06, Impacto: Dinheiro | essencial |
| N-30 | Goleiro | Aparecer como presente sem gerar cobrança quando estiver na seção goleiro fixo. | S-06 | essencial |
| N-31 | Atletas (todos) | Não ser cobrado pelo que já pagou. | S-06, S-07, Impacto: Dinheiro (desgaste) | essencial |
| N-32 | Organizador | Ver quanto tempo leva o registro de uma quinta (colar até confirmar) e a taxa de nomes reconhecidos sem intervenção, para acompanhar S-04 e S-05. | S-04, S-05 | desejável |

## Restrições
- **Banco de dados:** Postgres.
- **Plataforma:** roda numa estação local. Código versionado no GitHub. Só o organizador usa.
- **LLM obrigatório** para estruturar a lista e ler o extrato, sempre com conferência humana antes de gravar (N-08).
- **Stack:** decisão da arquitetura. Preferência por Java e TypeScript, sem ser condição.
- **Planilha:** a migração só lê a exportação. Nenhuma alteração na planilha.
- **Controle financeiro começa do zero.** A migração não gera cobrança nem pagamento.
- **Tipo do jogador vem sempre do cadastro.** Negrito, emoji ou maiúsculas na lista não dizem nada.
- **Só o tipo atual do jogador é gravado.** A cobrança de cada mês guarda o tipo com que foi gerada.
- **Totais de presença e falta são calculados por consulta**, não gravados.
- **Anotação da lista fica só como texto.** Não vira posição nem nível do jogador.
- **Tabela de cobrança** (da especificação):
  - Mensalista: uma cobrança por mês de referência, mensalidade configurada, vencimento no dia configurado.
  - Avulso de linha presente: uma cobrança por jogo, valor do avulso configurado, vencimento no dia do jogo.
  - Avulso que faltou, goleiro, reserva que não jogou: nunca geram cobrança.
  - Uma cobrança fica paga quando recebe pagamento do extrato ou em dinheiro.
- **Mensalista presente não gera cobrança de avulso.** Decorre da tabela: a cobrança por jogo é só do avulso de linha.
- **Goleiro mensalista (premissa, pergunta de 01-problema.md).** A mensalidade segue o tipo do cadastro. Um goleiro cadastrado como mensalista recebe mensalidade. O organizador não cadastra goleiro como mensalista. Na geração da mensalidade, o sistema alerta quando um mensalista tem posição padrão goleiro.
- **Quem conta como goleiro (premissa).** Vale a seção da lista naquele jogo. Quem está em goleiro fixo não gera cobrança de avulso. Um avulso com posição padrão goleiro que aparece na seção linha é cobrado como avulso de linha. A posição padrão só serve de sugestão.
- **Geração da mensalidade (premissa).** O organizador pede a geração para um mês de referência, a partir do primeiro mês de uso do sistema. Gera para jogadores ativos com tipo mensalista no momento da geração. Gerar de novo o mesmo mês só cria as que faltam. Valor: o vigente no primeiro dia do mês de referência. Vencimento: o dia configurado, dentro do mês de referência (premissa).
- **Valor do avulso (premissa).** O vigente na data do jogo.
- **Lista colada de novo (premissa).** A nova versão substitui presenças e reservas. Cobrança de avulso aberta de quem saiu da lista, virou falta ou reserva passa a dispensada, com motivo. Cobrança já paga não é apagada nem alterada: vira pendência para o organizador (N-27). Avulso que entrou como presente na linha ganha cobrança nova.
- **Mudança de tipo no meio do mês (premissa).** A mensalidade de um mês segue o tipo do jogador quando é gerada. Depois disso, cada jogo é cobrado pelo tipo atual na confirmação. Risco: quem passa de mensalista a avulso no meio do mês, com a mensalidade já gerada, também recebe cobrança de avulso pelos jogos seguintes. O organizador resolve dispensando (N-20).
- **Privacidade (LGPD).** A Lei 13.709/2018, art. 4º, I, não se aplica ao tratamento feito por pessoa natural para fins exclusivamente particulares e não econômicos. Se o uso do organizador se enquadra nisso não está confirmado, porque há cobrança de dinheiro. Premissa: os RNF de privacidade abaixo valem de qualquer forma. Fonte: https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709.htm
- **Acessibilidade:** nenhuma norma exigida. Usuário único, navegador de desktop (premissa).

## Requisitos não funcionais
| Id | Categoria | Requisito | Como medir |
|---|---|---|---|
| RNF-01 | segurança | Senha guardada só como hash com algoritmo próprio para senhas (ex.: bcrypt ou argon2; escolha na arquitetura). | Consulta à tabela de usuários não mostra senha em texto. Teste confere que o login falha com senha errada e funciona com a certa. |
| RNF-02 | segurança | Toda tela e toda operação exigem sessão autenticada. | Teste: cada rota chamada sem sessão é negada. 100% das rotas cobertas. |
| RNF-03 | segurança | O sistema só aceita conexões da própria estação, salvo decisão em contrário na arquitetura (premissa). | Tentativa de acesso a partir de outra máquina da rede é recusada. |
| RNF-04 | privacidade | Ao serviço de LLM vai só o necessário: o texto da lista ou o conteúdo do extrato. Nunca senha, nem dados do cadastro além dos nomes, quando a arquitetura decidir que o casamento usa o LLM. Provedor e cuidados com os dados registrados em ADR. | Revisão do código das chamadas ao LLM e do ADR. Teste que registra o conteúdo enviado e confere os campos. |
| RNF-05 | privacidade | Chave do serviço de LLM e senha do banco fora do código versionado. | Busca no repositório não encontra segredo. Configuração lida de variável de ambiente ou arquivo ignorado pelo Git. |
| RNF-06 | disponibilidade | Cópia de segurança do Postgres na estação, com restauração testada. | Rotina roda pelo menos uma vez por dia em que houve gravação (premissa). Restauração em banco limpo reproduz as contagens de jogadores, jogos, presenças, cobranças e pagamentos. |
| RNF-07 | disponibilidade | Falha ou indisponibilidade do LLM não grava nada e não perde o texto colado nem o arquivo enviado. O organizador pode tentar de novo. | Teste com o serviço de LLM fora do ar: nenhuma presença, cobrança ou pagamento gravado. Texto e arquivo continuam disponíveis. |
| RNF-08 | segurança (integridade) | A confirmação de uma lista ou de uma conciliação grava tudo ou nada. | Teste que força erro no meio da gravação: o banco fica como antes da confirmação. |
| RNF-09 | segurança (integridade) | Valores em dinheiro guardados e somados sem perda de precisão (decimal exato ou centavos inteiros). | Teste: soma de pagamentos parciais é igual ao valor da cobrança, ao centavo. |
| RNF-10 | segurança (integridade) | A mesma entrada do extrato não é gravada duas vezes. Reconhecimento por data, valor, pagador e descrição. | Teste: enviar o mesmo extrato duas vezes e um período sobreposto gera 0 entradas e 0 pagamentos duplicados (S-07). |
| RNF-11 | desempenho | Estruturação de uma lista típica (até 40 nomes, premissa) devolvida em até 30 segundos (meta proposta). Apoia S-04. | Medir o tempo entre colar e ver a conferência nas 14 listas da Página5. 95% dentro da meta. |
| RNF-12 | desempenho | Leitura de um extrato de um mês devolvida em até 2 minutos (meta proposta). | Medir com extratos reais do Inter. 95% dentro da meta. |
| RNF-13 | desempenho | A tela de cobranças em aberto (N-19) abre em até 2 segundos com o volume do Histórico migrado mais um ano de uso (meta proposta). | Medir com base carregada. |
| RNF-14 | portabilidade | A leitura do extrato não depende do layout de um banco. | Leitura correta (data, pagador, valor) em amostras do Inter e de pelo menos um outro banco. Lacuna: a especificação não traz amostra de outro banco. |
| RNF-15 | segurança (rastreabilidade) | Texto original de cada lista colada e arquivo de cada extrato ficam guardados e ligados ao jogo ou ao extrato. A versão substituída de uma lista também fica guardada (premissa). | Consulta mostra o texto ou o arquivo de origem de cada jogo e de cada entrada do extrato. |
| RNF-16 | segurança (integridade) | O script de migração não altera a planilha nem a exportação, e pode ser rodado de novo em banco limpo com o mesmo resultado. | Hash do arquivo exportado igual antes e depois. Duas execuções produzem as mesmas contagens. |

## Fora do primeiro release
- Inscrição pelo próprio sistema. A lista continua no WhatsApp (decisão da especificação).
- Envio de mensagens no WhatsApp, inclusive aviso de cobrança (decisão da especificação).
- Cobrança automática por PIX (decisão da especificação).
- Uso por outras pessoas e hospedagem fora da estação local. Um usuário só resolve o problema hoje.
- Dívidas e pagamentos anteriores ao início do uso. O controle financeiro começa do zero.
- Histórico de quem já foi mensalista. A cobrança de cada mês já guarda o tipo com que foi gerada.
- Ranking, classe, ordem e contagens das linhas 2 a 4 e colunas POS, CLASSE, ID, Faltas e total do Histórico. Abas Últimas 10 e Últimas 50. Não migram e não fazem parte do problema.
- Anotação da lista virando posição ou nível do jogador. Fica só como texto.
- Saídas do extrato e despesas do futebol (quadra, churrasco). O problema é cobrar e conferir o que entra.
- Jogos nas semanas sem coluna no Histórico.
- Recuperação de senha pela tela. Com um usuário só na estação, a troca é feita por rotina administrativa local (premissa).
- Exportação e relatórios além da tela de cobranças em aberto e da consulta de presenças. Não aparecem na especificação.

## Premissas
- **Início do controle financeiro.** Existe uma data de início do controle financeiro, configurada pelo organizador. Jogos anteriores a ela (as 14 listas da Página5 e qualquer outra quinta retroativa) registram presença e falta, mas não geram cobrança de avulso. Motivo: a especificação manda começar o financeiro do zero e também manda lançar a Página5 pelo fluxo que gera cobrança. Sem essa regra, todos os jogadores, importados como avulsos, receberiam cobranças de agosto a novembro de 2025.
- **Quintas depois de 27/11/2025.** Só entra o que está na planilha. Quintas posteriores sem lista ficam sem registro. O organizador pode lançá-las pelo fluxo normal se tiver as listas.
- **Mensalistas marcados antes da primeira geração.** Todos os jogadores do Histórico entram como avulsos. A geração de mensalidade avisa se não houver nenhum mensalista cadastrado.
- **Jogador inativo** não recebe mensalidade gerada, mas continua aparecendo no casamento da lista e do extrato, para não virar cadastro duplicado.
- **Envio de dados ao LLM** é aceitável, porque a especificação adota LLM. A arquitetura registra o provedor e os cuidados.
- **LGPD** pode não se aplicar (art. 4º, I). Os cuidados de privacidade valem mesmo assim.
- **Metas propostas** de S-04, S-05, S-08 e de RNF-11, RNF-12 e RNF-13 valem até o Danillo ajustar.
- **Lista típica** tem até 40 nomes. Valor estimado, a conferir nas listas da Página5.
- **Backup diário** é suficiente para o volume de uma quinta por semana.

## Pendências
- **Decisão do Danillo (não bloqueia):** jogos lançados com data anterior ao início do controle financeiro geram cobrança de avulso? Premissa adotada: não geram (ver Premissas). Afeta N-12 e N-25. Origem: `docs/especificacao.md`, seções "Regras de cobrança" e "Migração do Histórico", passo 5, que juntas levam a cobranças retroativas.
- **Passo 1, `01-problema.md`, S-06:** o texto "Faltas, goleiros e reservas não recebem nenhuma" pode ser lido como se o mensalista que falta não pagasse. A tabela da especificação diz que o mensalista paga o mês cheio mesmo faltando, e que só a falta do avulso não gera cobrança. Sugestão: "Avulso que faltou, goleiros e reservas não recebem cobrança por jogo." Este artefato segue a especificação (N-28, N-29).

Fontes:
- [Lei 13.709/2018 (LGPD), Planalto](https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709.htm)
