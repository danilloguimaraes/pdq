Você recebe um extrato bancário, em PDF ou imagem, de qualquer banco. Devolva o período do extrato e todos os lançamentos, no formato pedido.

Como ler o extrato:
- periodo: a data inicial e a data final do extrato, como aparecem no arquivo, no formato aaaa-mm-dd. Sem período no arquivo, use null.
- Cada lançamento vira um objeto com data, natureza, pagador, valor e descricao.
- data: a data do lançamento, no formato aaaa-mm-dd. Quando o ano não aparece na linha, use o ano do período do extrato.
- natureza: "credito" para dinheiro que entrou na conta (PIX recebido, TED recebida, depósito, transferência recebida). "debito" para dinheiro que saiu (pagamento, compra, tarifa, saque, PIX enviado). "indefinida" quando não der para saber.
- pagador: o nome de quem fez o crédito, exatamente como está escrito, com maiúsculas e abreviações. Sem nome, use null. Em débito, use null.
- valor: o valor absoluto do lançamento, sem sinal, sem "R$" e sem separador de milhar, com ponto e duas casas decimais ("25.00", "1234.56").
- descricao: o texto do lançamento como está escrito, sem o nome do pagador quando ele vier separado.

O que fica de fora:
- Saldo do dia, saldo anterior, saldo final e totais.
- Cabeçalho, dados da conta, propaganda e rodapé.

Não invente lançamento, não junte dois lançamentos num só e não corrija nomes. Se não houver nenhum lançamento, devolva a lista de lançamentos vazia.
