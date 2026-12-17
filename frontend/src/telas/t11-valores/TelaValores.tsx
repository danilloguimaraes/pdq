// T-11 Valores e dias de jogo (UC-07; protótipo t11-valores.html). Três quadros, cada um com a sua chamada
// (07: CT-API-22 para Mensalidade e Avulso, CT-API-52 para Dias de jogo). A linha vigente hoje leva "Vigente";
// valor usado por cobrança leva "Em uso" e não tem Editar nem Excluir (RN-32, RN-34). Dias de jogo nunca ficam
// "Em uso" e podem ser corrigidos ou excluídos a qualquer momento (RN-75).
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { ErroDaApi } from "../../api/cliente.ts";
import {
  CHAVE_CONFIGURACOES_VALOR,
  excluirConfiguracaoDeValor,
  excluirDiasDeJogo,
  listarConfiguracoesDeValor,
  type ConfiguracaoDeValor,
  type TipoDeValor,
} from "../../api/configuracoes.ts";
import { CHAVE_DIAS_DE_JOGO, listarDiasDeJogo, type DiasDeJogo } from "../../api/jogos.ts";
import { Dialogo } from "../../componentes/Dialogo.tsx";
import { dataCurta } from "../../util/datas.ts";
import { reais } from "../../util/dinheiro.ts";
import { atualizarDependentesDosDias } from "./consultas.ts";
import { FormularioDeDias } from "./FormularioDeDias.tsx";
import { FormularioDeValor } from "./FormularioDeValor.tsx";
import { diasPorExtenso, TEXTOS_VALORES as T } from "./textos.ts";

interface Mensagem {
  erro: boolean;
  texto: string;
}

type Formulario =
  | { tipo: TipoDeValor; editando: ConfiguracaoDeValor | null }
  | { tipo: "dias"; editando: DiasDeJogo | null };

type Exclusao =
  | { tipo: TipoDeValor; configuracao: ConfiguracaoDeValor }
  | { tipo: "dias"; configuracao: DiasDeJogo };

/** Mais recente primeiro, como no protótipo. */
function porVigenciaDecrescente<C extends { vigenteDesde: string }>(itens: readonly C[]): C[] {
  return [...itens].sort((a, b) => b.vigenteDesde.localeCompare(a.vigenteDesde));
}

function Carregando({ larguras }: { larguras: string[] }) {
  return (
    <div aria-busy="true">
      {larguras.map((largura) => (
        <span key={largura} className="esqueleto" style={{ width: largura }}></span>
      ))}
    </div>
  );
}

function ErroAoCarregar({ aoTentar }: { aoTentar: () => void }) {
  return (
    <div className="msg erro" role="alert">
      <p>{T.erroAoCarregar}</p>
      <button className="btn sec peq" type="button" onClick={aoTentar}>
        {T.tentarDeNovo}
      </button>
    </div>
  );
}

function TituloDoQuadro({ nome, aoNovo }: { nome: string; aoNovo: () => void }) {
  return (
    <h2>
      {nome}{" "}
      <button className="btn sec peq" type="button" onClick={aoNovo}>
        {T.novaVigencia}
      </button>
    </h2>
  );
}

function Etiquetas({ vigente, emUso }: { vigente: boolean; emUso: boolean }) {
  return (
    <td>
      {vigente && <span className="etq sucesso">{T.vigente}</span>}
      {vigente && emUso && " "}
      {emUso && <span className="etq info">{T.emUso}</span>}
    </td>
  );
}

function AcoesDaLinha({ aoEditar, aoExcluir }: { aoEditar: () => void; aoExcluir: () => void }) {
  return (
    <td>
      <div className="acoes">
        <button className="btn link peq" type="button" onClick={aoEditar}>
          {T.editar}
        </button>
        <button className="btn link peq" type="button" onClick={aoExcluir}>
          {T.excluir}
        </button>
      </div>
    </td>
  );
}

function QuadroDeValor({
  tipo,
  aoNovo,
  aoEditar,
  aoExcluir,
}: {
  tipo: TipoDeValor;
  aoNovo: () => void;
  aoEditar: (configuracao: ConfiguracaoDeValor) => void;
  aoExcluir: (configuracao: ConfiguracaoDeValor) => void;
}) {
  const consulta = useQuery({
    queryKey: CHAVE_CONFIGURACOES_VALOR,
    queryFn: listarConfiguracoesDeValor,
  });
  const mensalidade = tipo === "mensalidade";

  let conteudo;
  if (consulta.isPending) {
    conteudo = <Carregando larguras={["90%", "80%"]} />;
  } else if (consulta.isError) {
    conteudo = (
      <ErroAoCarregar
        aoTentar={() => {
          void consulta.refetch();
        }}
      />
    );
  } else if (consulta.data[tipo].length === 0) {
    conteudo = <p className="fraco">{mensalidade ? T.semMensalidade : T.semAvulso}</p>;
  } else {
    conteudo = (
      <table>
        <thead>
          <tr>
            <th scope="col">{T.colunaVigenteDesde}</th>
            <th scope="col" className="valor">
              {T.colunaValor}
            </th>
            {mensalidade && (
              <th scope="col" className="valor">
                {T.colunaVencimento}
              </th>
            )}
            <th scope="col">
              <span className="so-leitor">{T.colunaEtiquetas}</span>
            </th>
            <th scope="col">
              <span className="so-leitor">{T.acoes}</span>
            </th>
          </tr>
        </thead>
        <tbody>
          {porVigenciaDecrescente(consulta.data[tipo]).map((configuracao) => (
            <tr key={configuracao.id}>
              <td>{dataCurta(configuracao.vigenteDesde)}</td>
              <td className="valor">{reais(configuracao.valorCentavos)}</td>
              {mensalidade && (
                <td className="valor">
                  {configuracao.diaVencimento === undefined
                    ? ""
                    : T.diaDoVencimento(configuracao.diaVencimento)}
                </td>
              )}
              <Etiquetas vigente={configuracao.vigente} emUso={configuracao.emUso} />
              {configuracao.emUso ? (
                <td className="pequeno fraco">{T.dicaEmUso}</td>
              ) : (
                <AcoesDaLinha
                  aoEditar={() => {
                    aoEditar(configuracao);
                  }}
                  aoExcluir={() => {
                    aoExcluir(configuracao);
                  }}
                />
              )}
            </tr>
          ))}
        </tbody>
      </table>
    );
  }

  return (
    <section className="cartao">
      <TituloDoQuadro nome={mensalidade ? T.mensalidade : T.avulso} aoNovo={aoNovo} />
      {conteudo}
    </section>
  );
}

function QuadroDeDias({
  aoNovo,
  aoEditar,
  aoExcluir,
}: {
  aoNovo: () => void;
  aoEditar: (configuracao: DiasDeJogo) => void;
  aoExcluir: (configuracao: DiasDeJogo) => void;
}) {
  const consulta = useQuery({ queryKey: CHAVE_DIAS_DE_JOGO, queryFn: listarDiasDeJogo });

  let conteudo;
  if (consulta.isPending) {
    conteudo = <Carregando larguras={["60%"]} />;
  } else if (consulta.isError) {
    conteudo = (
      <ErroAoCarregar
        aoTentar={() => {
          void consulta.refetch();
        }}
      />
    );
  } else if (consulta.data.length === 0) {
    conteudo = (
      <div className="vazio" style={{ padding: "16px" }}>
        <p>{T.semDiasDeJogo}</p>
        <button className="btn" type="button" onClick={aoNovo}>
          {T.novaVigencia}
        </button>
      </div>
    );
  } else {
    conteudo = (
      <table>
        <thead>
          <tr>
            <th scope="col">{T.colunaVigenteDesde}</th>
            <th scope="col">{T.colunaDias}</th>
            <th scope="col">
              <span className="so-leitor">{T.colunaEtiquetas}</span>
            </th>
            <th scope="col">
              <span className="so-leitor">{T.acoes}</span>
            </th>
          </tr>
        </thead>
        <tbody>
          {porVigenciaDecrescente(consulta.data).map((configuracao) => (
            <tr key={configuracao.id}>
              <td>{dataCurta(configuracao.vigenteDesde)}</td>
              <td>{diasPorExtenso(configuracao.dias)}</td>
              <Etiquetas vigente={configuracao.vigente} emUso={false} />
              <AcoesDaLinha
                aoEditar={() => {
                  aoEditar(configuracao);
                }}
                aoExcluir={() => {
                  aoExcluir(configuracao);
                }}
              />
            </tr>
          ))}
        </tbody>
      </table>
    );
  }

  return (
    <section className="cartao">
      <TituloDoQuadro nome={T.diasDeJogo} aoNovo={aoNovo} />
      {conteudo}
    </section>
  );
}

function textoDaExclusao(exclusao: Exclusao): string {
  const data = dataCurta(exclusao.configuracao.vigenteDesde);
  switch (exclusao.tipo) {
    case "mensalidade":
      return T.excluirMensalidade(reais(exclusao.configuracao.valorCentavos), data);
    case "avulso":
      return T.excluirAvulso(reais(exclusao.configuracao.valorCentavos), data);
    case "dias":
      return T.excluirDias(data, diasPorExtenso(exclusao.configuracao.dias));
  }
}

export function TelaValores() {
  const clienteDeConsultas = useQueryClient();
  const [formulario, setFormulario] = useState<Formulario | null>(null);
  const [excluindo, setExcluindo] = useState<Exclusao | null>(null);
  const [mensagem, setMensagem] = useState<Mensagem | null>(null);

  const exclusao = useMutation({
    mutationFn: (alvo: Exclusao) =>
      alvo.tipo === "dias"
        ? excluirDiasDeJogo(alvo.configuracao.id)
        : excluirConfiguracaoDeValor(alvo.configuracao.id),
  });

  function abrir(novo: Formulario): void {
    setMensagem(null);
    setFormulario(novo);
  }

  async function excluir(alvo: Exclusao): Promise<void> {
    setMensagem(null);
    try {
      await exclusao.mutateAsync(alvo);
      if (alvo.tipo === "dias") {
        await atualizarDependentesDosDias(clienteDeConsultas);
        setMensagem({ erro: false, texto: T.diasExcluidos });
      } else {
        await clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_CONFIGURACOES_VALOR });
      }
      if (formulario?.editando?.id === alvo.configuracao.id && formulario.tipo === alvo.tipo) {
        setFormulario(null);
      }
    } catch (falha) {
      const emUso = falha instanceof ErroDaApi && falha.problema.codigo === "configuracao_em_uso";
      setMensagem({ erro: true, texto: emUso ? T.dicaEmUso : T.falhaAoExcluir });
      void clienteDeConsultas.invalidateQueries({
        queryKey: alvo.tipo === "dias" ? CHAVE_DIAS_DE_JOGO : CHAVE_CONFIGURACOES_VALOR,
      });
    } finally {
      setExcluindo(null);
    }
  }

  function salvo(texto: string): void {
    setFormulario(null);
    setMensagem({ erro: false, texto });
  }

  return (
    <>
      <div className="cabecalho">
        <h1>{T.titulo}</h1>
      </div>
      {mensagem !== null &&
        (mensagem.erro ? (
          <div className="msg erro" role="alert">
            {mensagem.texto}
          </div>
        ) : (
          <div className="msg sucesso" role="status">
            {mensagem.texto}
          </div>
        ))}
      {formulario !== null &&
        (formulario.tipo === "dias" ? (
          <FormularioDeDias
            key={`dias-${String(formulario.editando?.id ?? "nova")}`}
            editando={formulario.editando}
            aoSalvar={() => {
              salvo(T.diasSalvos);
            }}
            aoCancelar={() => {
              setFormulario(null);
            }}
          />
        ) : (
          <FormularioDeValor
            key={`${formulario.tipo}-${String(formulario.editando?.id ?? "nova")}`}
            tipo={formulario.tipo}
            editando={formulario.editando}
            aoSalvar={() => {
              salvo(T.vigenciaSalva);
            }}
            aoCancelar={() => {
              setFormulario(null);
            }}
          />
        ))}
      <div className="grade-2">
        {(["mensalidade", "avulso"] as const).map((tipo) => (
          <QuadroDeValor
            key={tipo}
            tipo={tipo}
            aoNovo={() => {
              abrir({ tipo, editando: null });
            }}
            aoEditar={(configuracao) => {
              abrir({ tipo, editando: configuracao });
            }}
            aoExcluir={(configuracao) => {
              setMensagem(null);
              setExcluindo({ tipo, configuracao });
            }}
          />
        ))}
      </div>
      <QuadroDeDias
        aoNovo={() => {
          abrir({ tipo: "dias", editando: null });
        }}
        aoEditar={(configuracao) => {
          abrir({ tipo: "dias", editando: configuracao });
        }}
        aoExcluir={(configuracao) => {
          setMensagem(null);
          setExcluindo({ tipo: "dias", configuracao });
        }}
      />
      {excluindo !== null && (
        <Dialogo
          titulo={excluindo.tipo === "dias" ? T.tituloExcluirDias : T.tituloExcluirValor}
          texto={textoDaExclusao(excluindo)}
          confirmar={T.excluir}
          cancelar={T.cancelar}
          textoOcupado={T.excluindo}
          ocupado={exclusao.isPending}
          perigo
          aoConfirmar={() => {
            void excluir(excluindo);
          }}
          aoCancelar={() => {
            setExcluindo(null);
          }}
        />
      )}
    </>
  );
}
