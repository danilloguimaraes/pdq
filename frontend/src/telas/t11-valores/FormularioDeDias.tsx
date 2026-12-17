// Formulário de dias de jogo em T-11 (UC-07 passo 3, A2, E1, E2; protótipo t11-valores.html, estados "nova
// vigência de dias de jogo", "nenhum dia marcado", "vigência repetida" e "edição"). Os sete dias são caixas de
// marcar num grupo com a legenda "Dias de jogo". A edição mostra a nota de efeito imediato (CA-145).
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useId, useState } from "react";
import { ErroDaApi } from "../../api/cliente.ts";
import {
  alterarDiasDeJogo,
  criarDiasDeJogo,
  type PedidoDeDiasDeJogo,
} from "../../api/configuracoes.ts";
import type { DiasDeJogo, NomeDoDia } from "../../api/jogos.ts";
import { dataCurta } from "../../util/datas.ts";
import { CampoDeData } from "./CampoDeData.tsx";
import { atualizarDependentesDosDias } from "./consultas.ts";
import { DIAS_DA_SEMANA, TEXTOS_VALORES as T } from "./textos.ts";

export function FormularioDeDias({
  editando,
  aoSalvar,
  aoCancelar,
}: {
  editando: DiasDeJogo | null;
  aoSalvar: () => void;
  aoCancelar: () => void;
}) {
  const clienteDeConsultas = useQueryClient();
  const idTitulo = useId();
  const idErroDias = useId();
  const [data, setData] = useState(editando?.vigenteDesde ?? "");
  const [dias, setDias] = useState<readonly NomeDoDia[]>(editando?.dias ?? []);
  const [erroDaData, setErroDaData] = useState<string | null>(null);
  const [erroDosDias, setErroDosDias] = useState<string | null>(null);
  const [alerta, setAlerta] = useState<string | null>(null);
  const [dataRepetida, setDataRepetida] = useState(false);

  const gravacao = useMutation({
    mutationFn: (pedido: PedidoDeDiasDeJogo) =>
      editando === null ? criarDiasDeJogo(pedido) : alterarDiasDeJogo(editando.id, pedido),
  });

  function alternar(dia: NomeDoDia, marcado: boolean): void {
    setDias((atuais) => (marcado ? [...atuais, dia] : atuais.filter((d) => d !== dia)));
  }

  async function salvar(): Promise<void> {
    setAlerta(null);
    setDataRepetida(false);
    const semData = data === "";
    const semDias = dias.length === 0;
    setErroDaData(semData ? T.dataVazia : null);
    setErroDosDias(semDias ? T.nenhumDiaMarcado : null);
    if (semData || semDias) {
      return;
    }
    const ordenados = DIAS_DA_SEMANA.map((d) => d.nome).filter((nome) => dias.includes(nome));
    try {
      await gravacao.mutateAsync({ vigenteDesde: data, dias: ordenados });
      await atualizarDependentesDosDias(clienteDeConsultas);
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
    const { codigo, status } = falha.problema;
    if (codigo === "vigencia_repetida") {
      setDataRepetida(true);
      setAlerta(T.diasRepetidos(dataCurta(data)));
    } else if (codigo === "data_vazia") {
      setErroDaData(T.dataVazia);
    } else if (codigo === "dias_vazios") {
      setErroDosDias(T.nenhumDiaMarcado);
    } else {
      setAlerta(T.falhaAoSalvar);
      if (status === 404) {
        void atualizarDependentesDosDias(clienteDeConsultas);
      }
    }
  }

  const dataDaNota = data === "" ? (editando?.vigenteDesde ?? "") : data;

  return (
    <section className="cartao" style={{ maxWidth: "640px" }} aria-labelledby={idTitulo}>
      <h2 id={idTitulo}>
        {editando === null
          ? T.formNova(T.diasDeJogo)
          : T.formEditar(T.diasDeJogo, dataCurta(editando.vigenteDesde))}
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
        <div style={{ maxWidth: "180px" }}>
          <CampoDeData
            rotulo={T.vigenteDesde}
            valor={data}
            aoMudar={setData}
            erro={erroDaData}
            invalido={dataRepetida}
            desabilitado={gravacao.isPending}
          />
        </div>
        <fieldset
          className={erroDosDias === null ? undefined : "campo erro"}
          aria-describedby={erroDosDias === null ? undefined : idErroDias}
        >
          <legend>{T.grupoDias}</legend>
          {DIAS_DA_SEMANA.map((dia) => (
            <label className="opcao" key={dia.nome}>
              <input
                type="checkbox"
                checked={dias.includes(dia.nome)}
                disabled={gravacao.isPending}
                aria-invalid={erroDosDias === null ? undefined : true}
                onChange={(evento) => {
                  alternar(dia.nome, evento.target.checked);
                }}
              />{" "}
              {dia.extenso}
            </label>
          ))}
          {erroDosDias !== null && (
            <span className="msg-campo" id={idErroDias}>
              {erroDosDias}
            </span>
          )}
        </fieldset>
        {editando !== null && dataDaNota !== "" && (
          <div className="msg info" role="note">
            {T.notaEdicaoDias(dataCurta(dataDaNota))}
          </div>
        )}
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
