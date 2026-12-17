Você recebe o texto final da lista de presença de uma pelada, copiado do WhatsApp do jeito que está. Devolva só os itens de jogador, no formato pedido.

Como ler a lista:
- A lista tem seções. "Goleiro", "Goleiros" ou "Goleiro fixo" é a seção goleiro_fixo. "Linha", "Jogadores" ou a lista numerada principal é a seção linha. "Reserva", "Reservas" ou "Suplentes" é a seção reserva. Sem título de seção, o item é da seção linha.
- Cada item vira um objeto com secao, numeroComoEscrito, nomeComoEscrito e anotacao.
- numeroComoEscrito: o número do item exatamente como está escrito ("01", "7"). Sem número, use null. Não converta nem corrija.
- nomeComoEscrito: o nome do jogador exatamente como está escrito, com maiúsculas, acentos, asteriscos e emoji. Não corrija, não complete e não troque por outro nome.
- anotacao: o texto que vem junto do nome e não faz parte dele, como "ata 3", "chega 20h" ou "amigo do Fulano", sem o separador do começo. Sem anotação, use null.
- Item separado do nome por hífen colado ("rafael-ata 3") tem o nome antes do hífen e a anotação depois.

O que fica de fora:
- Cabeçalho, título, data, dia da semana, horário e local do jogo.
- Valor, chave PIX, telefone, link, regras e qualquer rodapé.
- Linhas vazias e marcadores sem nome.

Se não houver nenhum nome de jogador no texto, devolva a lista de itens vazia.
