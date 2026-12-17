// Ação "Dispensar" de T-13 e T-15 (UC-12). Só aparece em cobrança aberta: paga, isenta e dispensada não recebem esta
// ação (E2, CA-88, RN-84), e quem decide é a tela que a inclui. Abre D-02 no lugar reservado da tela e, ao gravar,
// mostra a mensagem de sucesso da tela.
import { useAcoesDaTela } from "../../componentes/acoesDaTela.ts";
import { DialogoDispensa, type CobrancaADispensar } from "./DialogoDispensa.tsx";
import { TEXTOS_DISPENSA as T } from "./textos.ts";

interface Propriedades {
  cobranca: CobrancaADispensar;
  jogador: string;
}

export function AcaoDispensar({ cobranca, jogador }: Propriedades) {
  const { mostrar, avisar } = useAcoesDaTela();
  return (
    <button
      className="btn link peq"
      type="button"
      onClick={() => {
        avisar(null);
        mostrar(
          <DialogoDispensa
            key={cobranca.id}
            cobranca={cobranca}
            jogador={jogador}
            aoFechar={() => {
              mostrar(null);
            }}
            aoDispensar={() => {
              mostrar(null);
              avisar({ texto: T.sucesso, erro: false });
            }}
          />,
        );
      }}
    >
      {T.acao}
    </button>
  );
}
