# 04 Domínio

Entradas: `docs/quadro/03-casos-de-uso/` (índice e UC-01 a UC-17; UC-01 a UC-16 validados no V2; volta 3 com UC-02 a UC-08, UC-11, UC-15, UC-16 alterados e UC-17 novo), `docs/quadro/historico/03-casos-de-uso-v2/` (base da comparação), `docs/quadro/02-necessidades.md`, `docs/quadro/pendencias.md` e o modelo de dados de `docs/especificacao.md`. Volta de alinhamento anterior: `docs/quadro/07-arquitetura.md`, ADR-05, ADR-06 (P-22) e as decisões do Danillo no V3/V4 (P-09, P-10, P-11, P-27). Volta 3 do domínio: foto e contatos do jogador (RN-77, RN-78), perfil do local (RN-79, RN-80), configuração de dias de jogo (RN-31, RN-75), vários jogos por data (RN-13), partida avulsa (RN-14), marcação "conta nas partidas da mensalidade" (RN-76), N de partidas (RN-81) e benefício (RN-82 a RN-85). O modelo parte das onze tabelas da especificação. As mudanças estão em "Premissas", item "Diferenças em relação ao modelo da especificação". Da planilha só entra a aba Histórico. Jogo migrado nunca gera cobrança. Tecnologia e banco ficam para o passo 7.

## Glossário
| Termo | Significado | Aparece em |
|---|---|---|
| Organizador | Único usuário do sistema. Faz todas as operações. | Todos os UCs |
| Usuário | Credencial de acesso: login, hash da senha, ativo ou inativo. Criado só pela rotina administrativa local. | UC-01, RN-03 |
| Sessão | Acesso autenticado do organizador. Sem ela, nenhuma tela nem operação. | UC-01, RN-01 |
| Jogador (atleta) | Pessoa que aparece em listas, presenças, cobranças ou extratos. Não usa o sistema. | UC-02, UC-05, UC-10, UC-15, UC-17 |
| Tipo do jogador | Mensalista ou avulso. Só o tipo atual fica gravado. | UC-02, RN-05, RN-21 |
| Mensalista | Jogador com tipo mensalista. Paga uma mensalidade por mês e nenhuma cobrança por jogo, nem em partida avulsa. | UC-08, RN-36, RN-39 |
| Avulso | Jogador com tipo avulso. Paga por jogo em que esteve presente na linha. Também nomeia a cobrança desse jogador (cobrança de avulso) e o tipo de configuração de valor. Não se confunde com partida avulsa, que é um jogo. | UC-05, RN-25, RN-14 |
| Convidado / convidante | O convidante é o jogador que trouxe o convidado. Fica no cadastro do convidado. | UC-02, RN-07, RN-24, RN-67 |
| Posição padrão | Goleiro, linha ou vazia. Serve só de sugestão. | UC-02, RN-06, RN-40, RN-65 |
| Goleiro | Quem está na seção goleiro fixo da lista daquele jogo. Não gera cobrança por jogo. | UC-05, RN-25 |
| Apelido | Outro texto que identifica o mesmo jogador na lista ou no extrato. | UC-02, UC-05, UC-10, UC-15, RN-08, RN-53, RN-67 |
| Origem do apelido | Lista, extrato, migração ou cadastro. | UC-02 A2, UC-05 A1 a A3 |
| Apelido de lista | Nome como escrito de um item que, na confirmação, difere do nome e dos apelidos do jogador escolhido. Vira apelido com origem lista (INV-42). | UC-05 A1 a A3, RN-24, RN-28a, UC-06, CA-25, CA-113, CA-120 |
| Comparação de nomes | Comparação que ignora maiúsculas e minúsculas, acentos, espaços nas pontas ou repetidos, emoji, símbolos e as marcas de formatação do WhatsApp (`*`, `_`, `~` e crase), e trata letras estilizadas como letras comuns (normalização NFKD). Hífen, parênteses e outras pontuações contam. Vale para nome, apelido, local e pagador (ADR-06). Foto, contatos e dados do local não entram. | RN-09, UC-02, UC-03, UC-05, UC-10, UC-15, CA-29 |
| Ativo / inativo | Situação do jogador. O inativo não recebe mensalidade, mas continua no casamento de nomes e pode manter benefício. | UC-02, RN-10, RN-36, RN-82 |
| Foto do jogador | Imagem opcional do jogador, no máximo uma. Aparece no perfil e na lista de jogadores. | UC-02 A6 a A8, RN-77 |
| Iniciais | O que aparece no lugar da foto: primeira letra do primeiro e do último nome; nome de uma palavra, só a primeira letra. Calculadas, nunca gravadas. | UC-02, RN-77, CA-122 |
| Contatos do jogador | Telefone, e-mail, WhatsApp, Instagram, LinkedIn e Facebook, todos opcionais. Aparecem como links. Não entram no casamento de nomes. | UC-02 A9, RN-78 |
| Local | Onde o jogo acontece. Nome único pela comparação de nomes. | UC-03, UC-04, UC-15, RN-11 |
| Perfil do local | Fotos, endereço, contatos e observações do local, todos opcionais. | UC-03 A3 a A6, RN-79, RN-80 |
| Endereço | Texto livre do local, em uma ou mais linhas. Com endereço, o perfil oferece link para o mapa. | UC-03, RN-79 |
| Contatos do local | Telefone, WhatsApp, e-mail, site e Instagram, todos opcionais. | UC-03 A4, RN-79 |
| Observações | Texto livre do local. | UC-03, RN-79 |
| Foto do local | Imagem da galeria do local, com posição e legenda opcional. Zero ou mais por local. | UC-03 A5, A6, RN-80 |
| Galeria | As fotos do local, na ordem em que foram adicionadas. | UC-03 A3, RN-80 |
| Legenda | Texto opcional de uma foto do local. É o texto alternativo da imagem. Não é editada depois. | UC-03, RN-80 |
| Texto alternativo | Legenda da foto ou, sem legenda, "Foto {n} de {local}", com n a posição atual na galeria. Calculado, nunca gravado. | UC-03, RN-80, CA-131 |
| Jogo | Um jogo com data e local, aberto pelo organizador ou migrado. Pode haver mais de um na mesma data. Data e local o descrevem, não o identificam. | UC-04, UC-05, UC-06, UC-14, UC-15, RN-13 |
| Dia de jogo | Data cujo dia da semana está na configuração de dias de jogo vigente nela. Sem configuração vigente, a data não é dia de jogo. Substitui a "quinta" fixa. Calculado, nunca gravado. | UC-04, UC-07, UC-08, RN-75 |
| Configuração de dias de jogo | Um ou mais dias da semana (segunda a domingo) com data "vigente desde". Sem valor, fora de cobrança. | UC-07, RN-31, RN-75 |
| Partida avulsa | Jogo de origem sistema cuja data não é dia de jogo. Normal, sem limite, sem aviso. Segue as mesmas regras de lista, presença e cobrança de qualquer jogo. Calculada, nunca gravada. Não se confunde com jogador avulso nem com cobrança de avulso. | UC-04, UC-08, RN-14 |
| Conta nas partidas da mensalidade | Marcação de todo jogo de origem sistema, marcada por padrão. Diz se o jogo soma no N. Só informa: não muda presença, cobrança nem valor. Jogo migrado não tem marcação e conta sempre. | UC-04 A4, RN-76, RN-81 |
| Partidas da mensalidade (N) | Número de partidas do mês de referência: jogos do mês que contam mais dias de jogo de hoje em diante sem jogo. Calculado a cada consulta, nunca gravado. Mostrado como "R$ {valor} por {N} partidas". | UC-08, UC-11, RN-81 |
| Realizada / prevista | Na formação de N: jogo com data até hoje é realizado; jogo com data futura e dia de jogo sem jogo de hoje em diante são previstos. | UC-08, RN-81 |
| Origem do jogo | Sistema (aberto pelo organizador) ou migração (vindo do Histórico). | UC-04, UC-14, RN-15, RN-16, RN-66 |
| Situação do jogo | Aberto (sem lista confirmada) ou conferido (lista confirmada ou migrado). | UC-04, UC-05, RN-15 |
| Lista | Texto final da lista do WhatsApp, colado pelo organizador. | UC-05, UC-06 |
| Versão da lista | Cada texto colado e confirmado para um jogo. A atual vale. As anteriores ficam guardadas com a data da troca. | UC-06, UC-14, RN-28 |
| Estruturar | Pedir ao serviço de LLM que separe o texto em itens. | UC-05, RN-19 |
| Item da lista | Uma linha de jogador estruturada: seção, número, nome como escrito, anotação. | UC-05, RN-19 |
| Seção | Goleiro fixo, linha ou reserva. Vazia nas presenças migradas. | UC-05, RN-22, RN-68 |
| Número na lista | Posição do item na lista, sem zero à esquerda. Pode faltar na reserva e na presença migrada. | UC-05, RN-19 |
| Nome como escrito | Texto do nome no item, sem alteração. Fica guardado na presença e aparece na consulta do jogo (T-08). Vazio na presença migrada. | UC-05, UC-14, RN-24 |
| Anotação | Texto que vem depois do nome (posição, nível, convidante, brincadeira). Fica só como texto. | UC-05, RN-27 |
| Classificação | Reconhecido, dúvida ou novo, resultado do casamento do nome com o cadastro. | UC-05, RN-20 |
| Conferência | Etapa em que o organizador revisa e corrige o que foi lido, antes de confirmar. Nenhum dado de negócio é gravado durante ela. | UC-05, UC-06, UC-10, RN-26, RN-55 |
| Leitura guardada do extrato | Resultado da última leitura bem-sucedida de um arquivo de extrato, guardado como dado técnico. Não é entrada nem pagamento (ADR-05). | UC-10, RN-55 |
| Confirmar | Gravar de uma vez o resultado de uma conferência. | UC-05, UC-06, UC-08, UC-10 |
| Presença | Registro de um jogador na lista de um jogo, com seção, número, nome como escrito, situação e anotação. | UC-05, UC-14, UC-15 |
| Situação da presença | Presente, falta ou reserva. | UC-05, RN-22, RN-65 |
| Falta | Estava em goleiro fixo ou linha e não foi. O "F" da planilha. | UC-05, UC-15, RN-22 |
| Reserva | Estava na seção reserva e não jogou. Sem presença e sem cobrança. | UC-05, RN-22 |
| Colar de novo (recolagem) | Substituir a lista de um jogo conferido por nova versão, depois de nova conferência. | UC-06, RN-28, RN-29 |
| Configuração | Regra com tipo e data "vigente desde". Três tipos: mensalidade, avulso e dias de jogo. | UC-07, RN-31 a RN-35, RN-75 |
| Configuração de valor | Configuração de mensalidade (valor e dia de vencimento) ou de avulso (valor). É a única que fica ligada a cobrança. | UC-07, RN-31, RN-34 |
| Vigente | A configuração do mesmo tipo com a maior data "vigente desde" que não passa da data pedida. Vale para os três tipos. | RN-32, RN-75 |
| Cobrança | O que um jogador deve: mensalidade ou avulso. | UC-05, UC-06, UC-08 a UC-13 |
| Mensalidade | Cobrança de um mensalista para um mês de referência. | UC-08, RN-36 a RN-39 |
| Cobrança de avulso | Cobrança de um jogador avulso presente na linha de um jogo, inclusive de partida avulsa. | UC-05, UC-06, RN-25, RN-29 |
| Mês de referência | Mês ao qual a mensalidade se refere. | UC-08, UC-11 |
| Vencimento | Data em que a cobrança vence. | UC-07, UC-08, RN-25, RN-35, RN-38 |
| Vencida | Cobrança aberta com vencimento anterior a hoje. | UC-11, RN-57 |
| Situação da cobrança | Aberta, paga ou dispensada. | UC-09, UC-11, UC-12 |
| Em aberto | Cobrança na situação aberta, inclusive com pagamento parcial. Paga, isenta e dispensada não entram. | UC-11, RN-56 |
| Saldo | Valor da cobrança menos a soma dos pagamentos. | UC-09, RN-42 |
| Benefício | Abatimento ou isenção concedido a um jogador por ajudar na administração. No máximo um ativo por jogador. Vale para mensalidade e avulso até ser revogado. | UC-17, RN-82 |
| Percentual de abatimento | Inteiro de 1 a 100 do benefício. 100 é isenção. | UC-17, RN-82, RN-83 |
| Contribuição | Texto obrigatório do benefício que diz como o jogador ajuda (ex.: "organiza a lista"). | UC-17, RN-82 |
| Isenção | Benefício com percentual 100. | UC-17, RN-82, RN-84 |
| Valor cheio | Valor da configuração vigente usada na geração, antes do benefício. Fica guardado na cobrança. | UC-05, UC-08, UC-17, RN-25, RN-38, RN-83 |
| Abatimento | Valor cheio × percentual ÷ 100, arredondado ao centavo, meio centavo para cima. Calculado: valor cheio menos valor da cobrança. | UC-17, RN-83, CA-140 |
| Valor da cobrança | Valor cheio menos o abatimento. Igual ao valor cheio sem benefício. É o que saldo, pagamento, dispensa, conciliação e pendência usam. | RN-83 |
| Cobrança isenta | Cobrança gerada com percentual 100: valor R$ 0,00, paga, sem pagamento. Fora das cobranças em aberto e dos totais. Conta nas unicidades. | UC-05, UC-06, UC-08, UC-11, RN-84 |
| Pagamento | Valor que quita, no todo ou em parte, uma cobrança. | UC-09, UC-10, UC-13 |
| Forma do pagamento | Dinheiro ou extrato. | UC-09, UC-10, RN-41 |
| Pagamento parcial | Pagamento menor que o saldo. A cobrança continua aberta. | UC-09 A1, RN-52 |
| Pagamento adiantado | Pagamento de mensalidade de mês futuro, já gerada. | UC-08 A2, RN-52 |
| Dispensa | Deixar de cobrar uma cobrança, com motivo e data, sem apagá-la. | UC-06, UC-12, UC-13, RN-58 |
| Pendência | Aviso criado quando a recolagem afeta cobrança de avulso com pagamento. O organizador a resolve. No máximo uma aberta por cobrança. | UC-06, UC-13, RN-29, RN-59, RN-73 |
| Resolução da pendência | Manter, dispensar ou mover pagamentos. | UC-13, RN-60 |
| Mover pagamentos | Passar os pagamentos de uma cobrança para outras abertas, no todo ou em parte, mantendo data, forma e entrada do extrato. Um pagamento pode ser dividido entre destinos. | UC-13, RN-60 |
| Extrato | Arquivo (PDF ou imagem) de extrato bancário enviado pelo organizador. | UC-10, RN-45 |
| Entrada do extrato | Um crédito lido do extrato: data, nome do pagador, valor, descrição. | UC-10, RN-46 |
| Pagador / nome do pagador | Quem fez o crédito, como lido. Pode vir vazio. | UC-10, RN-49, RN-53 |
| Jogador pagador | Jogador escolhido na conferência como dono da entrada. | UC-10, RN-53 |
| Situação da entrada | Pendente, conciliada ou ignorada. | UC-10, RN-47 |
| Já importada | Entrada lida de novo que já tem registro gravado. Não volta para conciliação. | UC-10, RN-48 |
| Identidade da entrada | Data, valor, nome do pagador e descrição, como lidos. Serve para não gravar a mesma entrada duas vezes. | RN-48, RN-54 |
| Dado lido / dado corrigido | O que o serviço de LLM leu e o que o organizador corrigiu. | RN-54 |
| Valor não distribuído | Parte do valor da entrada que não foi para nenhuma cobrança. | RN-51 |
| Conciliação | Ligar entradas do extrato a jogadores e cobranças. | UC-10 |
| Sugestão | Jogador ou cobrança que o sistema propõe na conferência. | UC-10, RN-49, RN-50 |
| Prévia | Lista do que a geração de mensalidades vai criar, com N, benefício aplicado e alertas, antes de confirmar. | UC-08, RN-40, RN-81 |
| Serviço de LLM | Sistema externo que estrutura a lista e lê o extrato. | UC-05, UC-06, UC-10 |
| Histórico (aba) | Única aba da planilha que entra no sistema. | UC-15, UC-16 |
| Migração | Carga única do Histórico, por script. | UC-15 |
| Preparação / carga | Os dois modos do script: gerar o arquivo de revisão e gravar. | UC-15 |
| Arquivo de revisão | Arquivo em que o organizador confere nome, convidante e posição dos nomes compostos. | UC-15, RN-67 |
| Nome composto | Nome da coluna JOGADORES com convidante ou "GK" junto. | UC-15, RN-67 |
| GK | Marca de goleiro dentro do nome composto. | UC-15, RN-67 |
| Coluna de data | Coluna da aba Histórico com uma data na linha 5 e o local na linha 1. A data vem da planilha, sem conferir dia da semana nem dia de jogo. | UC-15, UC-16, RN-65 |
| Marca | Conteúdo da célula de uma coluna de data: X (presente), F (falta), "-" ou vazio (sem registro). | UC-15, UC-16, RN-65 |
| Conferência da migração | Relatório que compara contagens do banco com as marcas da aba: "confere" ou "diverge". | UC-16, RN-70, RN-71 |

## Entidades e objetos de valor
| Nome | Tipo | Atributos principais | Identidade |
|---|---|---|---|
| Usuário | entidade | login, hash da senha, ativo | login |
| Jogador | entidade | nome, tipo atual (mensalista, avulso), posição padrão (goleiro, linha, vazia), convidante (outro jogador, opcional), ativo, foto (opcional), contatos (opcionais), benefício (opcional) | id próprio. Nome não identifica: pode repetir (RN-04) |
| Apelido | objeto de valor (dentro de Jogador) | texto, origem (lista, extrato, migração, cadastro) | valor: texto normalizado dentro do jogador |
| Foto do jogador | objeto de valor (dentro de Jogador) | imagem | valor; no máximo uma por jogador; trocar substitui inteira (RN-77) |
| Contatos do jogador | objeto de valor (dentro de Jogador) | telefone, e-mail, WhatsApp, Instagram, LinkedIn, Facebook, cada um opcional e na forma normalizada (INV-44) | valor |
| Benefício | entidade (dentro de Jogador) | percentual de abatimento (1 a 100), contribuição, data da concessão ou da última alteração | o jogador: no máximo um ativo por jogador (RN-82) |
| Local | entidade | nome, endereço (opcional), contatos (opcionais), observações (opcional) | id próprio. Nome normalizado é único (RN-11) |
| Contatos do local | objeto de valor (dentro de Local) | telefone, WhatsApp, e-mail, site, Instagram, cada um opcional e na forma normalizada (INV-45) | valor |
| Foto do local | entidade (dentro de Local) | imagem, legenda (opcional), posição na galeria (ordem de adição) | id próprio dentro do local (removida uma a uma, RN-80) |
| Imagem | objeto de valor | arquivo guardado, tipo (JPG, PNG, WebP), tamanho (até 5 MB) | valor; mesma regra para foto do jogador e do local (RN-77, RN-80) |
| Jogo | entidade | data, local, origem (sistema, migração), situação (aberto, conferido), conta nas partidas da mensalidade (só origem sistema) | id próprio. Data e local não identificam: pode haver mais de um jogo na mesma data (RN-13) |
| Versão da lista | entidade (dentro de Jogo) | texto colado, confirmada em, substituída em (vazia na atual) | id próprio dentro do jogo |
| Presença | entidade (dentro de Jogo) | jogador, seção (goleiro fixo, linha, reserva ou vazia), número (opcional), nome como escrito (opcional; vem do item na confirmação; vazio na presença migrada), situação (presente, falta, reserva), anotação (opcional) | jogo + jogador (RN-23) |
| Configuração | entidade | tipo (mensalidade, avulso, dias de jogo), vigente desde; mensalidade: valor e dia de vencimento; avulso: valor; dias de jogo: dias da semana | tipo + vigente desde (RN-33) |
| Dias da semana | objeto de valor (dentro de Configuração de dias de jogo) | conjunto não vazio de dias, de segunda a domingo | valor |
| Cobrança | entidade | jogador, tipo (mensalidade, avulso), mês de referência (mensalidade) ou jogo (avulso), valor cheio, percentual de abatimento aplicado (opcional), contribuição aplicada (opcional), valor da cobrança, vencimento, configuração de valor usada, situação (aberta, paga, dispensada), gerada em, motivo e data da dispensa | id próprio |
| Pagamento | entidade (dentro de Cobrança) | data, valor, forma (dinheiro, extrato), entrada do extrato (vazia no dinheiro), observação | id próprio |
| Pendência | entidade | jogo, jogador, cobrança, motivo, criada em, situação (aberta, resolvida), resolução (manter, dispensar, mover), detalhes da resolução (motivo da dispensa, destinos e valores movidos), resolvida em | id próprio |
| Extrato | entidade | arquivo guardado, período (opcional), enviado em | id próprio |
| Entrada do extrato | entidade (dentro de Extrato) | dados lidos (data, nome do pagador, valor, descrição), dados corrigidos (data, nome do pagador, valor), situação (pendente, conciliada, ignorada), jogador pagador, motivo da ignorada | id próprio |
| Dinheiro | objeto de valor | quantia em reais, exata ao centavo | valor |
| Nome normalizado | objeto de valor | texto após a comparação de nomes: sem diferença de maiúsculas, acentos e espaços, sem emoji, símbolos e marcas `*`, `_`, `~` e crase, com letras estilizadas convertidas (NFKD). Hífen e parênteses ficam (RN-09, ADR-06) | valor |
| Mês de referência | objeto de valor | ano, mês | valor |
| Identidade da entrada | objeto de valor | data, valor, nome do pagador, descrição, como lidos | valor |
| Item da conferência da lista | objeto de valor (não gravado) | seção, número, nome como escrito, anotação, classificação, candidatos, jogador escolhido ou jogador novo proposto, situação marcada | só existe durante a conferência |
| Item da conferência do extrato | objeto de valor (não gravado) | entrada lida, dados corrigidos, jogador sugerido ou escolhido, partes (cobrança, valor), decisão (conciliar, ignorar, deixar pendente) | só existe durante a conferência |
| Valores derivados | objeto de valor (calculado, nunca gravado) | saldo e valor pago da cobrança, abatimento, isenta (percentual aplicado 100), valor não distribuído da entrada, vencida, totais de presença, falta e reserva, dia de jogo, partida avulsa, N de partidas do mês com as datas realizadas e previstas, iniciais do jogador, texto alternativo da foto do local | calculados na consulta (RN-42, RN-51, RN-57, RN-62, RN-14, RN-75, RN-77, RN-80, RN-81, RN-83, RN-84) |

A leitura guardada do extrato não é entidade de negócio. É dado técnico da arquitetura (ADR-05), ligado ao conteúdo do arquivo, e não cria entrada, pagamento nem apelido.

A cobrança guarda uma cópia do benefício aplicado (percentual e contribuição), não uma ligação ao Benefício. Alterar ou revogar o benefício não toca a cobrança (RN-85), e não há histórico de benefícios além dessa cópia (RN-82).

## Agregados
- **Usuário:** raiz Usuário; inclui só ele; consistência garantida: senha só como hash; só usuário ativo entra (RN-01 a RN-03, RNF-01).
- **Jogador:** raiz Jogador; inclui os apelidos, a foto, os contatos e o benefício; consistência garantida: nome e tipo obrigatórios, convidante diferente do próprio jogador, apelido não vazio e sem repetição no mesmo jogador pela comparação de nomes, no máximo uma foto com arquivo válido, contatos no formato e gravados todos ou nenhum, no máximo um benefício com percentual de 1 a 100 e contribuição, exclusão leva foto, contatos e benefício junto (RN-04 a RN-08, RN-77, RN-78, RN-82, UC-02 A4).
- **Local:** raiz Local; inclui os contatos e as fotos; consistência garantida: nome único pela comparação de nomes, local com jogo não é excluído, contatos e site no formato e gravados com o resto do formulário de uma vez, fotos na ordem de adição, envio de várias fotos tudo ou nada, exclusão leva as fotos junto (RN-11, RN-12, RN-79, RN-80).
- **Jogo:** raiz Jogo; inclui as presenças e as versões da lista; consistência garantida: um jogador por jogo, coerência entre seção e situação, seção vazia só no jogo migrado, troca de versão substitui todas as presenças de uma vez, jogo migrado imutável e sem marcação, marcação "conta nas partidas" em todo jogo de origem sistema (RN-14 a RN-17, RN-22, RN-23, RN-27, RN-28, RN-66, RN-68, RN-76).
- **Configuração:** raiz Configuração; inclui os dias da semana (no tipo dias de jogo); consistência garantida: atributos conforme o tipo, valor positivo com centavos, dia de 1 a 31 na mensalidade, ao menos um dia da semana nos dias de jogo, configuração de valor imutável depois de usada, configuração de dias de jogo livre para corrigir ou excluir (RN-31, RN-33, RN-34, RN-75).
- **Cobrança:** raiz Cobrança; inclui os pagamentos; consistência garantida: valor da cobrança coerente com valor cheio e percentual aplicado, soma dos pagamentos nunca passa do valor, situação paga quando o saldo é zero (inclusive a isenta), cobrança paga ou dispensada não recebe pagamento, dispensa com motivo e sem volta, valor cheio, benefício aplicado, valor, tipo e vencimento não mudam depois de gerados (RN-05, RN-25, RN-37, RN-41 a RN-44, RN-58, RN-83 a RN-85).
- **Pendência:** raiz Pendência; inclui só ela; consistência garantida: resolvida uma vez só, com resolução e data (RN-59, RN-60).
- **Extrato:** raiz Extrato; inclui as entradas; consistência garantida: arquivo guardado antes da leitura, dado lido nunca muda, situação da entrada só avança de pendente (RN-45 a RN-48, RN-54).
- **Operações que cruzam agregados** (cada uma grava tudo ou nada, RNF-08):
  - Confirmar a lista (UC-05): Jogo, Jogador (novos e apelidos de lista, INV-42), Cobrança (avulsos), lendo Configuração (avulso vigente) e o benefício de cada Jogador (INV-52). RN-26.
  - Confirmar a recolagem (UC-06): Jogo, Jogador (novos e apelidos de lista, INV-42), Cobrança, Pendência, lendo Configuração e benefício. RN-28 a RN-30.
  - Gerar mensalidades (UC-08): Cobrança, lendo Jogador (tipo, situação e benefício) e Configuração. RN-36 a RN-38, RN-83, RN-84.
  - Confirmar a conciliação (UC-10): Extrato, Cobrança (pagamentos), Jogador (apelidos de extrato). RN-51 a RN-55. O limite "soma das partes até o valor da entrada" cruza Extrato e Cobrança e é garantido por esta operação.
  - Resolver pendência (UC-13): Pendência e Cobranças de origem e destino. RN-60, RN-61.
  - Carga da migração (UC-15): Local, Jogador, Jogo. RN-66, RN-69.
  - Calcular N e a indicação de partida avulsa (UC-04, UC-08, UC-11): consulta só de leitura sobre Jogo (data, origem, marcação) e Configuração de dias de jogo. Nada é gravado (INV-48, INV-50).
  - Unicidades entre instâncias (um local por nome, uma mensalidade por jogador e mês, uma cobrança de avulso não dispensada por jogador e jogo, uma pendência aberta por cobrança, uma configuração por tipo e data, entrada repetida) são garantidas pela operação que cria o registro. O passo 7 decide como reforçar no armazenamento. Não há mais unicidade de jogo por data (RN-13).

## Relações
- Jogador 0..1 Jogador (convidante): quem trouxe o convidado. Um jogador pode ser convidante de vários.
- Jogador 1..n Apelido: outros textos do mesmo atleta.
- Jogador 0..1 Foto do jogador: imagem do perfil.
- Jogador 0..1 Benefício: abatimento ou isenção ativo.
- Local 0..n Foto do local: galeria, na ordem de adição.
- Local 1..n Jogo: onde cada jogo aconteceu.
- Jogo 1..n Presença: quem estava na lista daquele jogo (zero enquanto aberto).
- Jogador 1..n Presença: em que jogos o jogador esteve na lista.
- Jogo 0..n Versão da lista: textos colados; uma atual e as substituídas. Jogo migrado não tem versão.
- Configuração de dias de jogo, sem ligação gravada com Jogo: a indicação de partida avulsa e o N são calculados pela data do jogo e pela configuração vigente nela.
- Jogador 1..n Cobrança: o que o jogador deve.
- Jogo 0..n Cobrança de avulso: cobranças geradas por aquele jogo, inclusive partida avulsa. Jogo migrado nunca tem cobrança.
- Configuração de valor 1..n Cobrança: configuração usada para valor cheio e vencimento. Configuração de dias de jogo nunca se liga a cobrança.
- Cobrança 0..n Pagamento: o que já foi pago dela. Cobrança isenta tem zero.
- Entrada do extrato 0..n Pagamento: pagamentos de forma extrato ligados à entrada. Uma entrada pode quitar cobranças de mais de um jogador.
- Extrato 1..n Entrada do extrato: entradas lidas daquele arquivo.
- Entrada do extrato 0..1 Jogador (pagador): dono do crédito escolhido na conciliação.
- Cobrança 0..1 Pendência aberta: no máximo uma aberta por cobrança; as resolvidas ficam no histórico.
- Pendência 1 Jogo, 1 Jogador, 1 Cobrança: a cobrança de avulso afetada pela recolagem.
- Pendência 0..n Cobrança (destinos): para onde os pagamentos foram movidos, quando a resolução é mover.

## Invariantes
| Id | Regra | Vem de | Onde é garantida |
|---|---|---|---|
| INV-01 | Jogador tem nome não vazio e tipo (mensalista ou avulso). Nome repetido é aceito, com aviso. | RN-04, RN-05 | Jogador |
| INV-02 | Jogador novo nasce avulso e ativo, no cadastro, na conferência da lista e na migração. | RN-05, RN-24, RN-67 | Jogador |
| INV-03 | Convidante, quando houver, é outro jogador cadastrado, nunca o próprio. | RN-07 | Jogador |
| INV-04 | Apelido não é vazio e não se repete no mesmo jogador pela comparação de nomes (inclusive emoji, símbolos, marcas `*`, `_`, `~`, crase e letras estilizadas ignorados). Igual a nome ou apelido de outro jogador é aceito, com aviso. | RN-08, RN-09, ADR-06 | Jogador |
| INV-05 | Jogador com presença, cobrança, pagamento ou que é convidante de outro não é excluído, só inativado. Foto, contatos e benefício não impedem a exclusão e são removidos junto com o jogador. | RN-10, UC-02 A4 | Jogador (a operação de exclusão confere os registros ligados) |
| INV-06 | Cobrança guarda tipo, valor cheio, percentual e contribuição aplicados, valor da cobrança e vencimento com que foi gerada. Mudar o tipo do jogador, criar nova configuração ou conceder, alterar ou revogar benefício não altera cobrança existente, aberta, paga, isenta ou dispensada. | RN-05, RN-29 (a), RN-34, RN-83, RN-85 | Cobrança |
| INV-07 | Nome do local é único pela comparação de nomes (inclusive emoji, símbolos, marcas `*`, `_`, `~`, crase e letras estilizadas ignorados). Endereço, contatos, observações e fotos não entram na comparação. | RN-09, RN-11, RN-79, ADR-06 | Local |
| INV-08 | Local com jogo não é excluído. Fotos e dados dele continuam. | RN-12, UC-03 E2 | Local |
| INV-09 | Removida na volta 3. Pode haver mais de um jogo na mesma data, contando os migrados. A confirmação ao abrir jogo numa data que já tem jogo é regra da operação, não invariante (ver "Regras que não são invariantes"). | RN-13 | Nenhum |
| INV-10 | Jogo de origem sistema nasce aberto. Data e local só mudam enquanto aberto. Só jogo aberto é excluído. A marcação "conta nas partidas da mensalidade" segue INV-49 e muda também com o jogo conferido. | RN-15, RN-17, RN-76 | Jogo |
| INV-11 | Jogo de origem migração é conferido, não tem versão de lista, não tem marcação "conta nas partidas" (conta sempre, INV-49), não muda, não é excluído, não recebe lista colada e nunca tem cobrança. | RN-16, RN-66, RN-76 | Jogo; Cobrança de avulso só aceita jogo de origem sistema |
| INV-12 | Cada jogador aparece no máximo uma vez por jogo. | RN-23 | Jogo |
| INV-13 | Em jogo de origem sistema toda presença tem seção. Seção reserva se e só se situação reserva. Só goleiro fixo e linha podem ser presente ou falta. | RN-22 | Jogo |
| INV-14 | Seção vazia só existe em presença de jogo migrado. Presença migrada tem situação presente ou falta, sem seção, sem número, sem nome como escrito e sem anotação. | RN-65, RN-68 (P-07), P-22 | Jogo |
| INV-15 | Anotação e nome como escrito ficam só como texto na presença. Não alteram nenhum dado do jogador (o apelido de lista segue INV-42). | RN-27 | Jogo (Presença) |
| INV-16 | Jogo conferido de origem sistema tem exatamente uma versão atual da lista. Versão substituída fica guardada com a data da troca e nunca é apagada. As presenças são sempre as da versão atual. | RN-26, RN-28, RNF-15 | Jogo |
| INV-17 | Só jogo conferido de origem sistema aceita colar de novo. | RN-28 | Jogo |
| INV-18 | Cobrança de avulso só existe para jogador de tipo avulso na confirmação, na seção linha, presente, em jogo de origem sistema, no dia de jogo ou em partida avulsa. Valor cheio: avulso vigente na data do jogo. Valor da cobrança: segue INV-52. Vencimento: data do jogo. Mensalista, goleiro fixo, falta e reserva não recebem cobrança por jogo, inclusive em partida avulsa. | RN-14, RN-21, RN-25, RN-39 | Operação de confirmar a lista e a recolagem; Cobrança guarda o resultado |
| INV-19 | Há no máximo uma cobrança de avulso não dispensada por jogador e jogo. A cobrança isenta conta. | RN-25, RN-29 (d), RN-84 | Cobrança (unicidade verificada na confirmação) |
| INV-20 | Há no máximo uma mensalidade por jogador e mês de referência, em qualquer situação, inclusive dispensada ou isenta. | RN-37, RN-84 | Cobrança (unicidade verificada na geração) |
| INV-21 | Mensalidade usa a configuração de mensalidade vigente no primeiro dia do mês de referência: valor cheio e dia de vencimento. Valor da cobrança: segue INV-52. O vencimento cai dentro do mês. Dia inexistente vira o último dia do mês. | RN-35, RN-38 | Cobrança (gerada pela operação de gerar mensalidades) |
| INV-22 | Configuração tem tipo (mensalidade, avulso ou dias de jogo) e data "vigente desde". Mensalidade: valor maior que zero, com no máximo duas casas, e dia de vencimento de 1 a 31. Avulso: valor maior que zero, com no máximo duas casas, sem dia. Dias de jogo: um ou mais dias da semana, sem valor e sem dia de vencimento. | RN-31, RN-75 | Configuração |
| INV-23 | Não há duas configurações do mesmo tipo com a mesma data "vigente desde". Vale para os três tipos. | RN-33, RN-75 | Configuração |
| INV-24 | Configuração de valor (mensalidade ou avulso) usada por alguma cobrança não muda nem é excluída. Configuração de dias de jogo nunca fica ligada a cobrança e pode ser corrigida ou excluída a qualquer momento; o efeito é imediato no que é calculado dela (INV-47, INV-48, INV-50). | RN-34, RN-75, UC-07 A2 | Configuração (a operação confere o uso) |
| INV-25 | Todo valor em dinheiro é exato ao centavo, guardado e somado sem perda. | RN-31, RN-42, RN-83, RNF-09 | Objeto de valor Dinheiro |
| INV-26 | Saldo é o valor da cobrança menos a soma dos pagamentos. A soma nunca passa do valor. Cobrança não dispensada com saldo zero está paga, inclusive a isenta, de valor zero e sem pagamento; com saldo maior que zero, aberta. | RN-42, RN-52, RN-84 | Cobrança |
| INV-27 | Cobrança paga ou dispensada não recebe pagamento novo. Vale para a isenta. | RN-43, RN-84 | Cobrança |
| INV-28 | Pagamento tem data e valor maior que zero. Forma dinheiro: sem entrada do extrato e data não futura. Forma extrato: com entrada do extrato. | RN-41, RN-51, UC-09 E2 | Cobrança (Pagamento) |
| INV-29 | Só pagamento em dinheiro é excluído. Depois da exclusão, a situação segue INV-26: paga volta a aberta se o saldo passar de zero. A exclusão também é aceita em cobrança dispensada, que continua dispensada (INV-30). | RN-44, UC-09 A2, CA-115, decisão do Danillo (P-11) | Cobrança |
| INV-30 | Dispensa exige motivo e grava a data. Pela tela só cobrança aberta é dispensada. Cobrança paga só é dispensada por resolução de pendência ou, quando isenta (valor zero, sem pagamento), pela recolagem que tira o jogador da linha presente (motivo "lista substituída em dd/mm/aaaa", sem pendência). A dispensa não se desfaz. Os pagamentos continuam ligados à cobrança dispensada. | RN-29 (b), RN-58, RN-60, RN-84, CA-141 | Cobrança |
| INV-31 | O arquivo do extrato fica guardado no envio, antes da leitura, e todas as entradas gravadas ficam ligadas a ele. | RN-45, RNF-15 | Extrato |
| INV-32 | Entrada do extrato é sempre crédito, com data, valor maior que zero e descrição. Nome do pagador pode ser vazio. | RN-46 | Extrato |
| INV-33 | Para cada identidade de entrada, o número de entradas gravadas é o maior número de ocorrências dessa identidade num mesmo arquivo enviado. Reenvio ou período sobreposto não cria entrada nem pagamento repetido. | RN-48, RNF-10 | Operação de confirmar a conciliação; identidade guardada em Extrato |
| INV-34 | A entrada guarda o dado lido e o corrigido. O lido nunca muda e é o que forma a identidade. O pagamento usa o dado corrigido, quando houver. | RN-54 | Extrato |
| INV-35 | Soma dos pagamentos ligados a uma entrada não passa do valor da entrada. A sobra é o valor não distribuído, calculado. Entrada conciliada tem pelo menos um pagamento; pendente e ignorada não têm nenhum. | RN-47, RN-51 | Operação de confirmar a conciliação (cruza Extrato e Cobrança) |
| INV-36 | Pagamento só se liga a cobrança já gerada. Não existe pagamento sem cobrança nem crédito do jogador. | RN-51, RN-52 | Cobrança |
| INV-37 | Pendência só nasce na recolagem, para cobrança de avulso com pagamento de jogador que saiu da lista ou virou falta, reserva ou goleiro fixo. Cobrança isenta, sem pagamento, nunca gera pendência. Guarda jogo, jogador, cobrança, motivo e data. Há no máximo uma pendência aberta por cobrança: recolagem que afeta cobrança com pendência aberta não cria outra. Passa de aberta a resolvida uma vez, com resolução e data. Pendência aberta não bloqueia a cobrança: ela pode receber pagamento ou ser dispensada pela tela enquanto a pendência está aberta. | RN-29 (c), RN-59, RN-60, RN-73, RN-84, decisão do Danillo (P-10) | Pendência; unicidade verificada na confirmação da recolagem |
| INV-38 | Ao mover pagamentos, cada destino é cobrança aberta e recebe no máximo o seu saldo. O organizador pode mover todo o valor pago ou só parte. Um pagamento pode ser dividido entre destinos: cada parte vira um pagamento com a mesma data, forma e entrada do extrato, e a soma das partes (movidas e a que fica) é igual ao pagamento original. O que não for movido fica ligado à origem. A cobrança de origem passa a dispensada, com motivo. A entrada do extrato continua com a mesma soma ligada (INV-35). Na resolução vale o estado atual da cobrança. Se a cobrança de origem já foi dispensada pela tela, "dispensar" não se aplica; "manter" e "mover" são aceitos, e ao mover a origem continua dispensada com o motivo original (RN-74). | RN-60, RN-74, decisões do Danillo (P-09, P-10) | Operação de resolver pendência (Pendência e Cobranças) |
| INV-39 | Grava tudo ou nada: confirmação da lista, confirmação da recolagem, geração de mensalidades, confirmação da conciliação, resolução de pendência e carga da migração. Sem confirmação nenhum dado de negócio é gravado. Só ficam guardados antes da confirmação o arquivo do extrato (INV-31) e a última leitura bem-sucedida dele, como dado técnico (ADR-05). Nenhum dos dois cria entrada, pagamento nem apelido. | RN-26, RN-55, RN-61, RN-69, UC-08 E3, RNF-08, ADR-05 | Cada operação que cruza agregados |
| INV-40 | Totais de presença, falta e reserva nunca são gravados. São calculados das presenças. | RN-62 | Jogo (nenhum atributo de total) |
| INV-41 | A migração não cria cobrança, pagamento nem configuração de dias de jogo. Só vira jogo a coluna de data com pelo menos uma marca X ou F. A data do jogo migrado é a da planilha, sem conferir dia de jogo. | RN-65, RN-66, RN-75 | Operação de carga da migração |
| INV-42 | Na confirmação da lista ou da recolagem, o nome como escrito de cada item vira apelido de origem lista do jogador escolhido sempre que, pela comparação de nomes, difere do nome e de todos os apelidos desse jogador. Vale para item novo ligado a jogador existente, para jogador novo cadastrado com nome diferente do escrito (ex.: escrito "Caio", cadastrado "Caio Martins": "Caio" vira apelido) e para troca do jogador de item reconhecido. Igual ao nome ou a um apelido: nenhum apelido novo. | UC-05 A1 a A3, RN-24, RN-26, RN-28a, CA-25, CA-113, CA-120, decisão do Danillo (P-27) | Operação de confirmar a lista e a recolagem (Jogador, respeitando INV-04) |
| INV-43 | Jogador tem no máximo uma foto. Arquivo aceito: imagem legível JPG, PNG ou WebP de até 5 MB. Trocar substitui a anterior. Remover não se desfaz. Arquivo recusado não muda a foto atual; no cadastro, o jogador não é gravado com arquivo recusado. A foto não muda nenhum outro dado do jogador. Sem foto, valem as iniciais, calculadas do nome. | RN-77, UC-02 A6 a A8, E5, E7 | Jogador (objeto de valor Imagem) |
| INV-44 | Contatos do jogador (telefone, e-mail, WhatsApp, Instagram, LinkedIn, Facebook) são todos opcionais. Espaços nas pontas são ignorados e campo vazio é contato ausente. Cada contato preenchido segue o formato de RN-78 e fica na forma normalizada que gera o link: telefone e WhatsApp como os 10 ou 11 dígitos com DDD, sem "+55"; Instagram, LinkedIn e Facebook só como usuário. Com um campo inválido, nada do formulário é gravado. O mesmo contato em dois jogadores é aceito. Contatos não entram na comparação de nomes. | RN-78, UC-02 A9, E6 | Jogador (objeto de valor Contatos do jogador) |
| INV-45 | Endereço, contatos (telefone, WhatsApp, e-mail, site, Instagram) e observações do local são opcionais. Telefone, WhatsApp, e-mail e Instagram seguem INV-44. Site: endereço web sem espaços, domínio com pelo menos um ponto, com ou sem "http://" ou "https://". Nome, endereço, contatos e observações são gravados de uma vez: com um campo inválido, nada do formulário é gravado. | RN-79, UC-03 A4, E3 | Local |
| INV-46 | Local tem zero ou mais fotos, na ordem em que foram adicionadas. Cada arquivo segue a regra de INV-43. Legenda é opcional e não é editada depois. O texto alternativo é a legenda ou, sem ela, "Foto {n} de {local}", calculado pela posição atual. O envio de várias fotos é tudo ou nada: um arquivo recusado ou erro na gravação não adiciona nenhuma. Remover uma foto não se desfaz e mantém a ordem das outras. Excluir o local (só sem jogo, INV-08) apaga as fotos junto. Sem limite de quantidade. | RN-80, RN-12, UC-03 A2, A5, A6, E4, E5 | Local |
| INV-47 | Uma data é dia de jogo quando o dia da semana dela está na configuração de dias de jogo vigente nessa data (RN-32). Sem configuração vigente, a data não é dia de jogo. Dia de jogo é calculado, nunca gravado: corrigir ou excluir a configuração muda o resultado na hora, e uma nova vigência não muda as datas anteriores a ela. | RN-32, RN-75 | Configuração (consulta de vigência) |
| INV-48 | Partida avulsa é o jogo de origem sistema cuja data não é dia de jogo (INV-47). É calculada, nunca gravada: segue a data do jogo e a configuração de dias de jogo. Não tem limite, nem aviso, nem confirmação, e não muda lista, presença nem cobrança (INV-18 vale igual). Jogo migrado nunca é partida avulsa. | RN-14, UC-04 A2, CA-138, CA-143 | Jogo (consulta, sem atributo gravado) |
| INV-49 | Todo jogo de origem sistema tem a marcação "conta nas partidas da mensalidade", marcada por padrão ao abrir, no dia de jogo ou em partida avulsa. O organizador pode mudá-la com o jogo aberto ou conferido. Ela não muda presença, cobrança, valor, saldo nem vencimento. Corrigir data ou local não muda a marcação. Jogo migrado não tem marcação e conta sempre. | RN-76, UC-04 A2, A4 | Jogo |
| INV-50 | N de partidas do mês de referência é a soma de (a) jogos com data no mês que contam (origem sistema com a marcação, aberto ou conferido, e migrados), um por jogo, mesmo com mais de um na mesma data; e (b) datas do mês, de hoje em diante, que são dia de jogo e não têm nenhum jogo. Dia de jogo passado sem jogo não conta. Data com jogo desmarcado não conta nem como prevista. N é calculado a cada consulta e nunca gravado, nem na cobrança. N só informa: não muda valor, saldo nem vencimento. | RN-81, RN-13, RN-76 | Consulta sobre Jogo e Configuração (Cobrança não tem atributo N) |
| INV-51 | Jogador tem no máximo um benefício ativo. Benefício tem percentual de abatimento inteiro de 1 a 100 (100 é isenção), contribuição não vazia e a data da concessão ou da última alteração. Não tem data de fim: vale até ser revogado. Alterar substitui o atual e grava a data de hoje; revogar o retira sem guardar histórico. Não muda tipo, posição nem configuração. Jogador inativo pode manter o benefício. | RN-82, UC-17 A1 a A3, E1, E2 | Jogador (Benefício) |
| INV-52 | Ao gerar uma cobrança (confirmação da lista, confirmação da recolagem e geração de mensalidades), vale o benefício ativo do jogador nesse momento, não a data do jogo nem o mês de referência. Abatimento = valor cheio × percentual ÷ 100, arredondado ao centavo, meio centavo para cima. Valor da cobrança = valor cheio − abatimento. A cobrança guarda valor cheio, percentual, contribuição e valor da cobrança; sem benefício, percentual e contribuição ficam vazios e o valor é o cheio. Valor cheio é sempre maior que zero, por isso a configuração de valor vigente é exigida mesmo para o isento. Saldo, pagamentos, dispensa, conciliação e pendências usam o valor da cobrança. | RN-25, RN-29 (d), RN-38, RN-83, RNF-09, UC-05 E6, CA-140 | Operações de confirmar a lista, a recolagem e gerar mensalidades; Cobrança guarda o resultado |
| INV-53 | Cobrança gerada com percentual 100 é isenta: valor da cobrança R$ 0,00, nasce paga, sem pagamento. Isenta não está em aberto, não entra nos totais, não recebe pagamento (INV-27) e não gera pendência (INV-37). Conta nas unicidades (INV-19, INV-20). Só sai de paga para dispensada pela recolagem (INV-30). Fora da isenção, o valor da cobrança é maior que zero. | RN-56, RN-84, CA-139, CA-152, CA-155, CA-156 | Cobrança |

### Regras que não são invariantes
| RN | O que vira | Onde fica |
|---|---|---|
| RN-01 | Exigência de sessão em toda operação | Usuário e Sessão; aplicada pela arquitetura (passo 7) |
| RN-02 | Mesma mensagem para qualquer falha de entrada | Regra do Usuário na autenticação |
| RN-03 | Usuário criado e senha trocada só pela rotina administrativa | Regra do Usuário |
| RN-06 | Posição padrão é só sugestão | Regra do Jogador; quem decide a cobrança é a seção (INV-18) |
| RN-09 | Comparação de nomes, apelidos, locais e pagador: maiúsculas, acentos, espaços, emoji, símbolos, marcas `*`, `_`, `~` e crase ignorados; letras estilizadas normalizadas (NFKD), como no ADR-06 | Objeto de valor Nome normalizado |
| RN-13 | Ao abrir ou corrigir jogo numa data que já tem jogo (migrado ou não), o sistema mostra os existentes e pede confirmação, sem bloquear | Regra da operação de abrir e corrigir jogo (UC-04 A1); não há unicidade de data (INV-09 removida) |
| RN-18 | Vale a data do jogo, não a do cabeçalho | Regra da conferência da lista |
| RN-19 | O que a estruturação devolve | Regra do item da conferência da lista |
| RN-20 | Classificação reconhecido, dúvida, novo | Regra da conferência da lista. Critério de semelhança no passo 7 (ADR-06) |
| RN-24 | Dados sugeridos para o jogador novo | Regra da conferência da lista; o apelido do escrito segue INV-42 |
| RN-29 | Destino de cada cobrança na recolagem (a a d) | Operação de confirmar a recolagem, apoiada em INV-06, INV-18, INV-19, INV-30, INV-37, INV-52, INV-53 |
| RN-30 | Resumo das mudanças antes de confirmar, com valor e benefício aplicado | Regra da conferência da recolagem |
| RN-32 | Qual configuração é vigente numa data, nos três tipos | Regra de consulta de Configuração; base de INV-47 |
| RN-36 | Quem recebe mensalidade: ativo e mensalista na geração | Operação de gerar mensalidades |
| RN-39 | Mensalidade não depende de presença | Operação de gerar mensalidades e INV-18 |
| RN-40 | Alerta de mensalista com posição goleiro | Prévia da geração, sem bloquear |
| RN-49 | Sugestão de jogador pelo pagador | Regra da conferência do extrato |
| RN-50 | Sugestão de cobrança por valor e data | Regra da conferência do extrato |
| RN-53 | Pagador diferente vira apelido de origem extrato | Operação de confirmar a conciliação (Jogador) |
| RN-56 | O que é "em aberto"; paga, isenta e dispensada ficam de fora | Consulta de cobranças, apoiada em INV-53 |
| RN-57 | O que é "vencida" | Valor derivado da cobrança |
| RN-63 | Consulta inclui jogos migrados | Consulta de presenças |
| RN-64 | Migração só lê a exportação | Regra do script de migração (fora do modelo) |
| RN-65 | Mapeamento da aba, com a data da coluna sem conferir dia de jogo | Regra da migração, apoiada em INV-14 e INV-41 |
| RN-67 | Separação do nome composto e primeiro apelido | Regra da migração, apoiada em INV-02 e INV-04 |
| RN-70, RN-71, RN-72 | Conferência da migração, por jogador e por coluna de data | Consulta só de leitura sobre Jogo e Presença |
| RN-81 (texto) | Texto "R$ {valor} por {N} partidas": valor da própria mensalidade ou, no cartão da prévia, o vigente; datas realizadas e previstas, com as partidas avulsas indicadas; alerta sem configuração de dias de jogo no mês (UC-08 A3) | Consulta da prévia e das cobranças, apoiada em INV-48 e INV-50. Texto de N zero e do singular fica com a UX |

## Estados e transições
- **Usuário:** ativo → inativo quando a rotina administrativa o desativa; inativo → ativo quando a rotina o reativa.
- **Jogador:** ativo → inativo quando o organizador inativa (JogadorInativado); inativo → ativo quando reativa (JogadorReativado); ativo ou inativo → excluído quando o organizador exclui e não há registro ligado (INV-05), levando foto, contatos e benefício. O tipo muda livremente entre avulso e mensalista (TipoDoJogadorAlterado), sem efeito em cobranças já geradas.
- **Foto do jogador:** sem foto → com foto quando FotoDoJogadorDefinida; com foto → com foto (nova) quando FotoDoJogadorDefinida na troca; com foto → sem foto quando FotoDoJogadorRemovida. Arquivo recusado ou erro na gravação não muda o estado (INV-43).
- **Benefício:** sem benefício → ativo quando BeneficioConcedido; ativo → ativo (percentual, contribuição e data novos) quando BeneficioAlterado; ativo → sem benefício quando BeneficioRevogado ou quando o jogador é excluído. Não há estado "revogado" guardado (INV-51). Nenhuma transição muda cobrança gerada (INV-06).
- **Foto do local:** existe quando FotosDoLocalAdicionadas; existe → removida (final) quando FotoDoLocalRemovida ou quando o local é excluído.
- **Jogo (origem sistema):** aberto quando JogoAberto; aberto → aberto quando data ou local são corrigidos; aberto → excluído quando o organizador exclui; aberto → conferido quando ListaConfirmada; conferido → conferido, com nova versão atual, quando ListaSubstituida. Em aberto ou conferido, a marcação "conta nas partidas" inverte quando MarcacaoDePartidasAlterada, sem mudar a situação. A indicação de partida avulsa não é estado: é calculada da data e da configuração de dias de jogo (INV-48).
- **Jogo (origem migração):** nasce conferido quando MigracaoCarregada. Não tem transição nem marcação.
- **Presença (durante a conferência, antes de gravar):** goleiro fixo ou linha entra presente; presente → falta quando o organizador marca falta; falta → presente quando desmarca; reserva → presente quando o item vai para a linha (UC-05 A5). Depois de gravada, a presença só muda pela troca inteira da versão (ListaSubstituida). Presença migrada não muda.
- **Cobrança:** aberta quando CobrancaDeAvulsoGerada ou MensalidadesGeradas sem isenção; paga (isenta), direto, quando gerada com percentual 100, sem CobrancaPaga (INV-53); aberta → aberta quando recebe pagamento parcial; aberta → paga quando o saldo chega a zero (CobrancaPaga); paga → aberta quando um pagamento em dinheiro é excluído e o saldo passa de zero (CobrancaReaberta); aberta → dispensada quando o organizador dispensa (UC-12), quando a recolagem a dispensa (RN-29 b) ou quando uma pendência é resolvida com dispensar ou mover; paga → dispensada só por resolução de pendência (dispensar ou mover); paga (isenta) → dispensada só pela recolagem (RN-29 b, INV-30). Dispensada é final; a exclusão de pagamento em dinheiro não a tira de dispensada (INV-29). Pendência aberta não impede nenhuma dessas transições (INV-37).
- **Entrada do extrato:** a entrada lida só existe na conferência; ao confirmar a conciliação nasce pendente, conciliada ou ignorada; pendente → conciliada quando o organizador a concilia depois (UC-10 A3); pendente → ignorada quando a marca como ignorada. Conciliada e ignorada são finais (premissa).
- **Extrato:** enviado (arquivo guardado, sem entradas) quando ExtratoEnviado; enviado → com entradas quando ConciliacaoConfirmada. Leitura bem-sucedida fica guardada como dado técnico (ADR-05) e reabrir a conferência a reaproveita. Leitura com falha deixa o extrato enviado, e a leitura pode ser pedida de novo.
- **Configuração de valor (mensalidade, avulso):** livre (sem cobrança) → usada quando a primeira cobrança a usa. Livre pode ser corrigida ou excluída; usada não muda (INV-24). O estado é derivado, não gravado.
- **Configuração de dias de jogo:** sem estado de uso. Existe quando ConfiguracaoCriada; corrigida ou excluída a qualquer momento (ConfiguracaoCorrigida, ConfiguracaoExcluida), com efeito imediato no dia de jogo, na partida avulsa e no N (INV-24, INV-47).
- **Pendência:** aberta quando PendenciaCriada; aberta → resolvida quando PendenciaResolvida (manter, dispensar ou mover). Resolvida é final. Depois de resolvida, nova recolagem pode criar outra pendência para a mesma cobrança (INV-37).

## Eventos de domínio
- **JogadorCadastrado:** jogador criado no cadastro, na conferência da lista ou na migração. Dados: jogador, nome, tipo, posição padrão, convidante, origem do cadastro, foto e contatos informados no cadastro.
- **ApelidoAdicionado:** apelido novo num jogador (cadastro, lista, extrato ou migração). Dados: jogador, texto, origem.
- **TipoDoJogadorAlterado:** tipo trocado no cadastro. Dados: jogador, tipo anterior, tipo novo, data.
- **JogadorInativado / JogadorReativado:** troca de situação. Dados: jogador, data.
- **JogadorExcluido:** jogador sem registro ligado removido, com foto, contatos e benefício. Dados: jogador, data.
- **FotoDoJogadorDefinida:** foto adicionada ou trocada. Dados: jogador, imagem nova, se substituiu outra.
- **FotoDoJogadorRemovida:** foto removida com confirmação. Dados: jogador, data.
- **ContatosDoJogadorAlterados:** contatos informados, alterados ou apagados. Dados: jogador, contatos anteriores e novos.
- **BeneficioConcedido:** benefício gravado para jogador sem benefício. Dados: jogador, percentual, contribuição, data.
- **BeneficioAlterado:** percentual ou contribuição trocados. Dados: jogador, percentual e contribuição anteriores e novos, data.
- **BeneficioRevogado:** benefício retirado com confirmação. Dados: jogador, percentual e contribuição que valiam, data.
- **LocalCadastrado / LocalRenomeado / LocalExcluido:** local criado, renomeado ou excluído sem jogo (com as fotos). Dados: local, nome, data.
- **PerfilDoLocalAlterado:** endereço, contatos ou observações gravados. Dados: local, dados anteriores e novos.
- **FotosDoLocalAdicionadas:** envio de uma ou mais fotos gravado de uma vez. Dados: local, fotos (imagem, legenda, posição), quantidade.
- **FotoDoLocalRemovida:** foto removida com confirmação. Dados: local, foto, legenda, posição que tinha.
- **ConfiguracaoCriada:** nova configuração gravada. Dados: tipo, vigente desde; conforme o tipo, valor e dia de vencimento, valor, ou dias da semana.
- **ConfiguracaoCorrigida / ConfiguracaoExcluida:** configuração de valor livre ou configuração de dias de jogo corrigida ou excluída. Dados: tipo, vigente desde, dados anteriores e novos.
- **JogoAberto:** jogo de origem sistema criado. Dados: jogo, data, local, conta nas partidas da mensalidade.
- **MarcacaoDePartidasAlterada:** marcação "conta nas partidas da mensalidade" invertida num jogo de origem sistema. Dados: jogo, valor anterior, valor novo.
- **ListaConfirmada:** primeira lista de um jogo confirmada; o jogo passa a conferido. Dados: jogo, versão, presenças (jogador, seção, número, nome como escrito, situação), jogadores e apelidos novos, cobranças geradas.
- **ListaSubstituida:** recolagem confirmada. Dados: jogo, versão anterior com data da troca, versão nova, quem entrou, quem saiu, quem mudou de situação, jogadores e apelidos novos, cobranças criadas, cobranças dispensadas (inclusive isentas), pendências criadas.
- **CobrancaDeAvulsoGerada:** na confirmação ou na recolagem. Dados: cobrança, jogador, jogo, valor cheio, percentual e contribuição aplicados, valor da cobrança, isenta, vencimento, configuração usada.
- **MensalidadesGeradas:** geração confirmada para um mês. Dados: mês de referência, cobranças criadas (jogador, valor cheio, percentual e contribuição aplicados, valor da cobrança, isenta, vencimento), configuração usada.
- **PagamentoRegistrado:** pagamento ligado a uma cobrança. Dados: cobrança, valor, data, forma, entrada do extrato (se houver), saldo resultante.
- **PagamentoExcluido:** pagamento em dinheiro excluído. Dados: cobrança, pagamento, valor, saldo resultante.
- **CobrancaPaga:** saldo chegou a zero por pagamento. Dados: cobrança, data. A isenta nasce paga, sem este evento.
- **CobrancaReaberta:** saldo voltou a ser maior que zero depois de exclusão. Dados: cobrança, saldo.
- **CobrancaDispensada:** dispensa gravada. Dados: cobrança, motivo, data, origem (tela, recolagem, pendência), isenta, soma dos pagamentos que ficam nela.
- **PendenciaCriada:** recolagem afetou cobrança com pagamento sem pendência aberta. Dados: pendência, jogo, jogador, cobrança, motivo, data.
- **PendenciaResolvida:** resolução aplicada. Dados: pendência, resolução, motivo da dispensa (se houver), destinos e valores movidos (se houver), data.
- **PagamentoMovido:** pagamento, ou parte dele, passou de uma cobrança a outra na resolução de pendência. Dados: cobrança de origem, cobrança de destino, valor movido, valor que ficou na origem, data, forma e entrada do extrato mantidas.
- **ExtratoEnviado:** arquivo guardado. Dados: extrato, arquivo, enviado em.
- **ConciliacaoConfirmada:** conferência do extrato gravada. Dados: extrato, entradas gravadas (situação, dados lidos e corrigidos, jogador pagador), pagamentos criados, cobranças que ficaram pagas, apelidos de extrato criados, entradas já importadas ignoradas.
- **EntradaPendenteResolvida:** entrada pendente conciliada ou ignorada depois (UC-10 A3). Dados: entrada, nova situação, pagamentos criados.
- **MigracaoCarregada:** carga do Histórico gravada. Dados: contagens de locais, jogadores, apelidos, jogos, presenças e faltas; cobranças, pagamentos e configurações de dias de jogo iguais a zero.

## Premissas
- **P-07 tratada (RN-68).** A presença tem seção opcional. A seção fica vazia só em jogo migrado (INV-14). A presença migrada também não tem número, nome como escrito nem anotação, e a situação é só presente ou falta. A consulta do jogo migrado (UC-14, CA-98) mostra a lista num grupo só, sem seção. Como jogo migrado nunca gera cobrança (INV-11), a seção vazia não afeta nenhuma regra de cobrança.
- **Diferenças em relação ao modelo da especificação** (onze tabelas), vindas dos casos de uso validados e das voltas de alinhamento:
  - `jogador`: ganha foto (opcional, no máximo uma) e seis contatos opcionais (RN-77, RN-78).
  - `local`: ganha endereço, contatos (telefone, WhatsApp, e-mail, site, Instagram) e observações (RN-79). Nova entidade Foto do local (imagem, legenda, posição), dentro de Local (RN-80).
  - `jogo`: ganha origem (sistema, migração) e a marcação "conta nas partidas da mensalidade" (RN-76). Perde a unicidade de data (RN-13). O texto da lista sai do jogo e vai para a nova entidade Versão da lista (texto, confirmada em, substituída em), para guardar as versões anteriores (RN-28, RNF-15). Partida avulsa não é atributo: é calculada (INV-48).
  - `presenca`: seção e número passam a ser opcionais (RN-19, RN-68). Ganha nome como escrito, opcional, vazio na presença migrada (P-22, T-08).
  - `jogador_apelido`: origem passa a ser lista, extrato, migração ou cadastro (UC-02 A2, RN-67). A especificação só cita lista e extrato.
  - Configuração: ganha o tipo dias de jogo, com dias da semana e sem valor (RN-31, RN-75).
  - `cobranca`: ganha configuração usada (RN-34), motivo e data da dispensa (RN-58), gerada em, valor cheio, percentual e contribuição aplicados (RN-83). O valor existente passa a ser o valor da cobrança. Isenta e abatimento são calculados (INV-53). N de partidas não é atributo (INV-50).
  - `extrato_entrada`: ganha dados corrigidos ao lado dos lidos (RN-54), jogador pagador (RN-53) e motivo da ignorada (UC-10 A1). O valor não distribuído é calculado, não gravado.
  - `pagamento`: sem mudança de campos.
  - Novas entidades Pendência (RN-59) e Benefício (RN-82, dentro de Jogador).
  - Resultado: quinze entidades persistentes de negócio (as treze anteriores, mais Foto do local e Benefício). A foto do jogador é atributo do Jogador. Como viram tabelas e onde ficam os arquivos de imagem é decisão do passo 7. A leitura guardada do extrato é dado técnico, fora dessa conta (ADR-05).
- **Isenta é calculada, não gravada:** cobrança isenta é a de percentual aplicado 100, com valor zero (INV-53). Assim a marca nunca diverge do valor. Se o passo 7 preferir gravar a marca, ela deve seguir essa regra.
- **Benefício sem histórico (RN-82, premissa do UC-17):** o que foi aplicado fica copiado em cada cobrança. O Benefício fica dentro do Jogador porque a regra "um ativo por jogador" é do próprio jogador.
- **Configuração em uma entidade só:** os três tipos compartilham vigência (RN-32) e unicidade por tipo e data (RN-33). O que muda por tipo (atributos, imutabilidade depois de usada) está em INV-22 e INV-24.
- **Contatos guardados na forma normalizada (INV-44):** RN-78 diz que o Instagram fica só como usuário. Para telefone, WhatsApp, LinkedIn e Facebook, guardar só os dígitos ou o usuário é premissa deste passo, porque os links e o texto mostrado saem dessa forma.
- **Migração e datas repetidas:** a migração continua recusando data repetida na linha 5 da planilha (UC-15 E3). Isso valida a exportação; não é regra do domínio, que aceita vários jogos por data (RN-13).
- **Nome como escrito na presença** é o texto do item como veio na versão confirmada (com emoji e marcas, sem alteração). Na recolagem vem da nova versão, junto com as demais presenças.
- **Período do extrato** é informativo e opcional. Pode vir da leitura ou ficar vazio. Nenhuma regra depende dele, porque a repetição é tratada por entrada (INV-33).
- **Conferências não são gravadas como dado de negócio.** O texto colado e as correções da conferência vivem só enquanto o organizador trabalha (RN-26, RN-55). Se a conferência vai sobreviver a recarregar a página é decisão do passo 7. Antes da confirmação ficam guardados só o arquivo do extrato (INV-31) e a última leitura bem-sucedida dele, como dado técnico (ADR-05). Essa leitura não cria entrada, pagamento nem apelido (INV-39).
- **Entrada conciliada ou ignorada é final.** Nenhum UC a desfaz.
- **Data do pagamento vindo do extrato** é a data da entrada, a corrigida quando houver (INV-34).
- **Sessão** não é entidade de negócio. Vale como regra de acesso (RN-01) e fica com o passo 7.
- **Identidade técnica** (como gerar ids) fica com o passo 7. O domínio só exige as unicidades de INV-07, INV-12, INV-19, INV-20, INV-23, INV-33, INV-37 (pendência aberta por cobrança) e INV-51 (um benefício por jogador). A unicidade de jogo por data deixou de existir (INV-09 removida).

## Pendências
- **Passo 2:** resolvida; N-33 a N-38 criadas em `02-necessidades.md`.
- **Passo 7, `07-arquitetura.md` e ADRs:** a unicidade de jogo por data no armazenamento deve sair (INV-09 removida). Faltam: guarda das imagens do jogador e do local (INV-43, INV-46), configuração do tipo dias de jogo (INV-22), campos de benefício na cobrança (INV-52) e cálculo de N e de partida avulsa sem gravação (INV-48, INV-50).
- **Perguntas ao Danillo (premissas seguidas, as dos UCs):** vigência dos dias de jogo; marcação em todo jogo e mudável com o jogo conferido; jogo migrado conta sempre; percentual único para mensalidade e avulso; cobrança isenta gerada com R$ 0,00 e paga; benefício vale no momento da geração; sem histórico de benefícios; exclusão do local apaga as fotos; legenda não editável. Detalhe nas Pendências de UC-04, UC-07, UC-08, UC-17 e UC-03.
- **Continuam abertas, sem efeito no modelo:** P-04 (sobra da entrada vira valor não distribuído, calculado; INV-35), P-05 (dispensa sem volta; INV-30) e P-06 (cada linha do Histórico vira um jogador; INV-02), aceitas pelo Danillo no V2 conforme o índice de UCs.
- **Resolvidas nesta volta:** as pendências anteriores sobre RN-09 em UC-02, apelido de lista em UC-05 A2 e A3 (RN-24, RN-28a, CA-113, CA-120) e as decisões P-09, P-10 e P-11 em UC-06, UC-09 e UC-13 (RN-73, RN-74, CA-114, CA-115) já constam dos UCs.