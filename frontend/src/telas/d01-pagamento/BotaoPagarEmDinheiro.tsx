// "Pagar em dinheiro" de T-13 e T-15 (UC-09 passo 1). Só aparece em cobrança aberta: quem chama decide (E3, RN-43).
// Abre D-01 no lugar reservado da tela e, ao registrar, mostra a mensagem de sucesso da tela.
import { useAcoesDaTela } from "../../componentes/acoesDaTela.ts";
import { useSessao } from "../../app/sessao.ts";
import type { CobrancaParaPagar } from "./cobrancaParaPagar.ts";
import { DialogoPagamento } from "./DialogoPagamento.tsx";
import { TEXTOS_PAGAMENTO as T } from "./textos.ts";

interface Propriedades {
  cobranca: CobrancaParaPagar;
  jogador: string;
}

export function BotaoPagarEmDinheiro({ cobranca, jogador }: Propriedades) {
  const { mostrar, avisar } = useAcoesDaTela();
  const sessao = useSessao();
  const hoje = sessao.data?.hoje ?? "";
  return (
    <button
      className="btn sec peq"
      type="button"
      onClick={() => {
        avisar(null);
        mostrar(
          <DialogoPagamento
            key={cobranca.id}
            cobranca={cobranca}
            jogador={jogador}
            hoje={hoje}
            aoFechar={() => {
              mostrar(null);
            }}
            aoRegistrar={(mensagem) => {
              mostrar(null);
              avisar({ texto: mensagem, erro: false });
            }}
          />,
        );
      }}
    >
      {T.pagarEmDinheiro}
    </button>
  );
}
