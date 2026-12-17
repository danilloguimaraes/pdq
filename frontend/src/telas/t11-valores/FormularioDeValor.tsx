// Formulário de mensalidade ou avulso em T-11 (UC-07 passos 3 e 4, A1, E1 a E3; protótipo t11-valores.html,
// estados "nova vigência", "erro de campos" e "vigência repetida"). Os campos são conferidos aqui antes de enviar;
// o servidor confere de novo (CT-API-22).
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useId, useState } from "react";
import { ErroDaApi } from "../../api/cliente.ts";
import {
  CHAVE_CONFIGURACOES_VALOR,
  alterarConfiguracaoDeValor,
  criarConfiguracaoDeValor,
  type ConfiguracaoDeValor,
  type PedidoDeValor,
  type TipoDeValor,
} from "../../api/configuracoes.ts";
import { CampoDeTexto } from "../../componentes/CampoDeTexto.tsx";
import { dataCurta } from "../../util/datas.ts";
import { CampoDeData } from "./CampoDeData.tsx";
import { TEXTOS_VALORES as T } from "./textos.ts";
import { centavosDoTexto, diaDoTexto, textoDoValor } from "./valor.ts";

interface Erros {
  data: string | null;
  valor: string | null;
  dia: string | null;
}

const SEM_ERROS: Erros = { data: null, valor: null, dia: null };

const MENSAGEM_DO_CODIGO: Record<string, string> = {
  data_vazia: T.dataVazia,
  valor_invalido: T.valorInvalido,
  dia_invalido: T.diaInvalido,
};

export function FormularioDeValor({
  tipo,
  editando,
  aoSalvar,
  aoCancelar,
}: {
  tipo: TipoDeValor;
  editando: ConfiguracaoDeValor | null;
  aoSalvar: () => void;
  aoCancelar: () => void;
}) {
  const clienteDeConsultas = useQueryClient();
  const idTitulo = useId();
  const mensalidade = tipo === "mensalidade";
  const quadro = mensalidade ? T.mensalidade : T.avulso;
  const [data, setData] = useState(editando?.vigenteDesde ?? "");
  const [valor, setValor] = useState(editando === null ? "" : textoDoValor(editando.valorCentavos));
  const [dia, setDia] = useState(
    editando?.diaVencimento === undefined ? "" : String(editando.diaVencimento),
  );
  const [erros, setErros] = useState<Erros>(SEM_ERROS);
  const [alerta, setAlerta] = useState<string | null>(null);
  const [dataRepetida, setDataRepetida] = useState(false);

  const gravacao = useMutation({
    mutationFn: (pedido: PedidoDeValor) =>
      editando === null
        ? criarConfiguracaoDeValor(pedido)
        : alterarConfiguracaoDeValor(editando.id, pedido),
  });

  const diaDigitado = diaDoTexto(dia);
  const avisoDoFimDoMes = mensalidade && diaDigitado !== null && diaDigitado > 28;

  async function salvar(): Promise<void> {
    setAlerta(null);
    setDataRepetida(false);
    const centavos = centavosDoTexto(valor);
    const novos: Erros = {
      data: data === "" ? T.dataVazia : null,
      valor: centavos === null ? T.valorInvalido : null,
      dia: mensalidade && diaDigitado === null ? T.diaInvalido : null,
    };
    setErros(novos);
    if (centavos === null || novos.data !== null || novos.dia !== null) {
      return;
    }
    try {
      await gravacao.mutateAsync({
        tipo,
        vigenteDesde: data,
        valorCentavos: centavos,
        diaVencimento: mensalidade ? diaDigitado : null,
      });
      await clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_CONFIGURACOES_VALOR });
      aoSalvar();
    } catch (falha) {
      tratarFalha(falha);
    }
  }

  function tratarFalha(falha: unknown): void {
    if (!(falha instanceof ErroDaApi)) {
      setAlerta(T.falhaAoSalvar);
      return;
    }
    const { problema } = falha;
    if (problema.codigo === "vigencia_repetida") {
      setDataRepetida(true);
      setAlerta(T.vigenciaRepetida(tipo, dataCurta(data)));
      return;
    }
    if (problema.codigo === "configuracao_em_uso") {
      setAlerta(T.dicaEmUso);
      void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_CONFIGURACOES_VALOR });
      return;
    }
    const campos = problema.campos ?? [];
    const doCampo = (campo: string): string | null => {
      const codigo = campos.find((c) => c.campo === campo)?.codigo;
      return codigo === undefined ? null : (MENSAGEM_DO_CODIGO[codigo] ?? T.falhaAoSalvar);
    };
    const novos: Erros = {
      data: doCampo("vigenteDesde"),
      valor: doCampo("valorCentavos"),
      dia: doCampo("diaVencimento"),
    };
    if (novos.data === null && novos.valor === null && novos.dia === null) {
      setAlerta(T.falhaAoSalvar);
      if (problema.status === 404) {
        void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_CONFIGURACOES_VALOR });
      }
      return;
    }
    setErros(novos);
  }

  return (
    <section className="cartao" style={{ maxWidth: "640px" }} aria-labelledby={idTitulo}>
      <h2 id={idTitulo}>
        {editando === null
          ? T.formNova(quadro)
          : T.formEditar(quadro, dataCurta(editando.vigenteDesde))}
      </h2>
      {alerta !== null && (
        <div className="msg erro" role="alert">
          {alerta}
        </div>
      )}
      <form
        noValidate
        onSubmit={(evento) => {
          evento.preventDefault();
          void salvar();
        }}
      >
        <div className="linha-campos">
          <CampoDeData
            rotulo={T.vigenteDesde}
            valor={data}
            aoMudar={setData}
            erro={erros.data}
            invalido={dataRepetida}
            desabilitado={gravacao.isPending}
          />
          <CampoDeTexto
            rotulo={T.valor}
            valor={valor}
            aoMudar={setValor}
            ajuda={T.ajudaValor}
            erro={erros.valor}
          />
          {mensalidade && (
            <CampoDeTexto rotulo={T.diaVencimento} valor={dia} aoMudar={setDia} erro={erros.dia} />
          )}
        </div>
        {avisoDoFimDoMes && <div className="msg info">{T.dia29a31}</div>}
        <div className="acoes">
          <button className="btn" type="submit" disabled={gravacao.isPending}>
            {gravacao.isPending ? T.salvando : T.salvar}
          </button>
          <button
            className="btn link"
            type="button"
            disabled={gravacao.isPending}
            onClick={aoCancelar}
          >
            {T.cancelar}
          </button>
        </div>
      </form>
    </section>
  );
}
