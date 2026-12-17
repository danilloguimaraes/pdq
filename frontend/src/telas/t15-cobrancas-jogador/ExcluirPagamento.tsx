// "Excluir" de um pagamento em dinheiro em T-15 (UC-09 A2, E4; RN-44, INV-29; CT-API-29). Só o pagamento em
// dinheiro tem o botão, em cobrança aberta, paga ou dispensada. A confirmação diz o efeito na cobrança.
import { useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import {
  CHAVE_COBRANCAS,
  type CobrancaDoJogador,
  type PagamentoDaCobranca,
} from "../../api/cobrancas.ts";
import { excluirPagamento } from "../../api/pagamentos.ts";
import { Dialogo } from "../../componentes/Dialogo.tsx";
import { useAcoesDaTela } from "../../componentes/acoesDaTela.ts";
import { dataCurta } from "../../util/datas.ts";
import { reais } from "../../util/dinheiro.ts";
import { TEXTOS_EXCLUSAO as T } from "../d01-pagamento/textos.ts";

interface Propriedades {
  cobranca: CobrancaDoJogador;
  pagamento: PagamentoDaCobranca;
}

function textoDaConfirmacao(cobranca: CobrancaDoJogador, pagamento: PagamentoDaCobranca): string {
  const valor = reais(pagamento.valorCentavos);
  const data = dataCurta(pagamento.data);
  const novoSaldo = reais(cobranca.saldoCentavos + pagamento.valorCentavos);
  if (cobranca.situacao === "dispensada") return T.textoDispensada(valor, data);
  if (cobranca.situacao === "paga") return T.textoPaga(valor, data, novoSaldo);
  return T.textoAberta(valor, data, novoSaldo);
}

function Confirmacao({
  cobranca,
  pagamento,
  aoFechar,
  aoConcluir,
}: Propriedades & { aoFechar: () => void; aoConcluir: (texto: string, erro: boolean) => void }) {
  const clienteDeConsultas = useQueryClient();
  const [ocupado, setOcupado] = useState(false);

  async function excluir(): Promise<void> {
    setOcupado(true);
    try {
      const { cobranca: depois } = await excluirPagamento(cobranca.id, pagamento.id);
      await clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_COBRANCAS });
      if (depois.situacao === "dispensada") {
        aoConcluir(T.sucessoDispensada, false);
      } else if (cobranca.situacao === "paga") {
        aoConcluir(T.sucessoPaga, false);
      } else {
        aoConcluir(T.sucessoAberta(reais(depois.saldoCentavos)), false);
      }
    } catch {
      await clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_COBRANCAS });
      aoConcluir(T.erro, true);
    }
  }

  return (
    <Dialogo
      titulo={T.titulo}
      texto={textoDaConfirmacao(cobranca, pagamento)}
      confirmar={T.confirmar}
      cancelar={T.cancelar}
      textoOcupado={T.excluindo}
      ocupado={ocupado}
      perigo
      aoCancelar={aoFechar}
      aoConfirmar={() => {
        void excluir();
      }}
    />
  );
}

export function ExcluirPagamento({ cobranca, pagamento }: Propriedades) {
  const { mostrar, avisar } = useAcoesDaTela();
  if (pagamento.forma !== "dinheiro") {
    return null;
  }
  return (
    <button
      className="btn link peq"
      type="button"
      onClick={() => {
        avisar(null);
        mostrar(
          <Confirmacao
            key={pagamento.id}
            cobranca={cobranca}
            pagamento={pagamento}
            aoFechar={() => {
              mostrar(null);
            }}
            aoConcluir={(texto, erro) => {
              mostrar(null);
              avisar({ texto, erro });
            }}
          />,
        );
      }}
    >
      {T.excluir}
    </button>
  );
}
