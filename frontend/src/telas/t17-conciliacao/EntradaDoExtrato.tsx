// Uma entrada a decidir em T-17 (UC-10 passos 8 e 9, A1 a A5; RN-49 a RN-54; protótipo t17-conciliacao.html).
// A decisão começa em "Pendente". "Aceitar sugestão" leva o jogador e as cobranças sugeridos; "Conciliar" deixa
// escolher o pagador e ligar cobranças à mão.
import { useQuery } from "@tanstack/react-query";
import { useId, useState } from "react";
import {
  chaveDasCobrancasDoJogador,
  cobrancasAbertasDoJogador,
  type CobrancaCitada,
  type JogadorCitado,
} from "../../api/extratos.ts";
import type { JogadorNaLista } from "../../api/jogadores.ts";
import { dataCurta } from "../../util/datas.ts";
import { reais } from "../../util/dinheiro.ts";
import { chaveDeNome } from "../../util/textos.ts";
import { TEXTOS_EXTRATOS as T } from "../t16-extratos/textos.ts";
import {
  apelidoNovo,
  centavosDigitados,
  cobrancaComDono,
  descricaoDaCobranca,
  idDaEntrada,
  pagadorAtual,
  rotuloDaEntrada,
  somaDasPartes,
  valorAtual,
  valorParaCampo,
  type EntradaADecidir,
  type Escolha,
} from "./conferencia.ts";

const OUTRO = "outro";

interface Propriedades {
  entrada: EntradaADecidir;
  escolha: Escolha;
  jogadores: readonly JogadorNaLista[];
  jogadoresPorId: ReadonlyMap<number, JogadorNaLista> | null;
  erros: readonly string[];
  aoMudar: (escolha: Escolha) => void;
}

function opcoesDePagador(entrada: EntradaADecidir, escolha: Escolha): JogadorCitado[] {
  const todos = [entrada.sugestao.jogador, ...entrada.sugestao.candidatos, escolha.jogador];
  const vistos = new Set<number>();
  const opcoes: JogadorCitado[] = [];
  for (const jogador of todos) {
    if (jogador !== null && !vistos.has(jogador.id)) {
      vistos.add(jogador.id);
      opcoes.push(jogador);
    }
  }
  return opcoes;
}

function Sugerido({ entrada }: { entrada: EntradaADecidir }) {
  const { jogador, candidatos, partes } = entrada.sugestao;
  if (jogador === null && candidatos.length > 0) {
    return (
      <p className="pequeno">
        {T.candidatos} {candidatos.map((candidato) => candidato.nome).join(", ")}
      </p>
    );
  }
  if (jogador === null) {
    return <p className="pequeno fraco">{T.semSugestao}</p>;
  }
  const distribuido = partes.reduce((soma, parte) => soma + parte.valorCentavos, 0);
  const sobra = entrada.lida.valorCentavos - distribuido;
  return (
    <p className="pequeno">
      {T.sugestao} <strong>{jogador.nome}</strong>
      {partes.map((parte) => (
        <span key={parte.cobranca.id}>
          {" · "}
          {cobrancaComDono(parte.cobranca)} · {T.parte.toLowerCase()} {reais(parte.valorCentavos)}
        </span>
      ))}
      {partes.length > 0 && sobra > 0 && ` · ${T.sobraria(reais(sobra))}`}
    </p>
  );
}

function BuscaDeJogador({
  id,
  jogadores,
  escolhido,
  aoEscolher,
}: {
  id: string;
  jogadores: readonly JogadorNaLista[];
  escolhido: JogadorCitado | null;
  aoEscolher: (jogador: JogadorCitado) => void;
}) {
  const [texto, setTexto] = useState(escolhido?.nome ?? "");
  const [aberta, setAberta] = useState(false);
  const idLista = `${id}-opcoes`;
  const chave = chaveDeNome(texto);
  const achados =
    chave === ""
      ? []
      : jogadores
          .filter(
            (jogador) =>
              chaveDeNome(jogador.nome).includes(chave) ||
              jogador.apelidos.some((apelido) => chaveDeNome(apelido.texto).includes(chave)),
          )
          .slice(0, 8);
  return (
    <div className="campo">
      <label htmlFor={id}>{T.jogadorPagador}</label>
      <input
        id={id}
        type="search"
        role="combobox"
        aria-expanded={aberta && achados.length > 0}
        aria-controls={idLista}
        aria-autocomplete="list"
        placeholder={T.buscarJogador}
        autoComplete="off"
        value={texto}
        onChange={(evento) => {
          setTexto(evento.target.value);
          setAberta(true);
        }}
      />
      {aberta && chave !== "" && (
        <ul className="lista-opcoes" id={idLista} role="listbox" aria-label={T.jogadorPagador}>
          {achados.map((jogador) => (
            <li
              key={jogador.id}
              role="option"
              aria-selected={escolhido?.id === jogador.id}
              tabIndex={-1}
              onClick={() => {
                setTexto(jogador.nome);
                setAberta(false);
                aoEscolher({ id: jogador.id, nome: jogador.nome });
              }}
              onKeyDown={(evento) => {
                if (evento.key === "Enter") {
                  setTexto(jogador.nome);
                  setAberta(false);
                  aoEscolher({ id: jogador.id, nome: jogador.nome });
                }
              }}
            >
              {jogador.nome}
            </li>
          ))}
          {achados.length === 0 && <li className="fraco">{T.nenhumJogador}</li>}
        </ul>
      )}
    </div>
  );
}

function AdicionarCobranca({
  id,
  pagador,
  jogadores,
  ligadas,
  aoAdicionar,
}: {
  id: string;
  pagador: JogadorCitado | null;
  jogadores: readonly JogadorNaLista[];
  ligadas: ReadonlySet<number>;
  aoAdicionar: (cobranca: CobrancaCitada) => void;
}) {
  const [deOutro, setDeOutro] = useState(false);
  const [outroDono, setOutroDono] = useState<JogadorCitado | null>(null);
  const [escolhida, setEscolhida] = useState("");
  const dono = deOutro ? outroDono : pagador;
  const cobrancas = useQuery({
    queryKey: chaveDasCobrancasDoJogador(dono?.id ?? 0),
    queryFn: () => cobrancasAbertasDoJogador(dono?.id ?? 0),
    enabled: dono !== null,
  });
  const abertas = (cobrancas.data ?? []).filter((cobranca) => !ligadas.has(cobranca.id));

  function adicionar(): void {
    const cobranca = abertas.find((outra) => String(outra.id) === escolhida);
    if (cobranca === undefined || dono === null) return;
    aoAdicionar({
      id: cobranca.id,
      jogador: dono,
      tipo: cobranca.tipo,
      referencia: cobranca.referencia,
      saldoCentavos: cobranca.saldoCentavos,
    });
    setEscolhida("");
    setDeOutro(false);
    setOutroDono(null);
  }

  return (
    <div className="linha-campos" style={{ alignItems: "flex-end" }}>
      <div className="campo" style={{ marginBottom: 0 }}>
        <label htmlFor={`${id}-cobranca`}>{T.adicionarCobranca}</label>
        <select
          id={`${id}-cobranca`}
          value={escolhida}
          onChange={(evento) => {
            const valor = evento.target.value;
            if (valor === OUTRO) {
              setDeOutro(true);
              setOutroDono(null);
              setEscolhida("");
              return;
            }
            setEscolhida(valor);
          }}
        >
          <option value="">{T.escolhaCobranca}</option>
          {abertas.map((cobranca) => (
            <option key={cobranca.id} value={String(cobranca.id)}>
              {descricaoDaCobranca(cobranca)} · {T.saldo(reais(cobranca.saldoCentavos))}
            </option>
          ))}
          <option value={OUTRO}>{T.deOutroJogador}</option>
        </select>
        {dono !== null && cobrancas.isSuccess && abertas.length === 0 && (
          <span className="ajuda">{T.semCobrancaAberta}</span>
        )}
      </div>
      {deOutro && (
        <div className="campo" style={{ marginBottom: 0 }}>
          <label htmlFor={`${id}-dono`}>{T.jogador}</label>
          <select
            id={`${id}-dono`}
            value={outroDono === null ? "" : String(outroDono.id)}
            onChange={(evento) => {
              const jogador = jogadores.find((outro) => String(outro.id) === evento.target.value);
              setOutroDono(jogador === undefined ? null : { id: jogador.id, nome: jogador.nome });
              setEscolhida("");
            }}
          >
            <option value="">{T.escolhaJogador}</option>
            {jogadores.map((jogador) => (
              <option key={jogador.id} value={String(jogador.id)}>
                {jogador.nome}
              </option>
            ))}
          </select>
        </div>
      )}
      <button className="btn sec peq" type="button" disabled={escolhida === ""} onClick={adicionar}>
        {T.adicionar}
      </button>
    </div>
  );
}

export function EntradaDoExtrato({
  entrada,
  escolha,
  jogadores,
  jogadoresPorId,
  erros,
  aoMudar,
}: Propriedades) {
  const id = useId().replace(/:/gu, "");
  const idRotulo = `${id}-rotulo`;
  const { lida, sugestao } = entrada;
  const valor = valorAtual(entrada, escolha);
  const opcoes = opcoesDePagador(entrada, escolha);
  const buscando = escolha.buscando || opcoes.length === 0;

  function mudar(parcial: Partial<Escolha>): void {
    aoMudar({ ...escolha, ...parcial });
  }

  function aceitarSugestao(): void {
    mudar({
      decisao: "conciliar",
      jogador: sugestao.jogador,
      buscando: false,
      partes: sugestao.partes.map((parte) => ({
        cobranca: parte.cobranca,
        valor: valorParaCampo(parte.valorCentavos),
      })),
    });
  }

  function conciliar(): void {
    const jogador = escolha.jogador ?? sugestao.jogador;
    mudar({
      decisao: "conciliar",
      jogador,
      buscando: opcoesDePagador(entrada, escolha).length === 0,
    });
  }

  function adicionarParte(cobranca: CobrancaCitada): void {
    const restante = valor - somaDasPartes(escolha);
    const parte =
      restante > 0 ? Math.min(restante, cobranca.saldoCentavos) : cobranca.saldoCentavos;
    mudar({ partes: [...escolha.partes, { cobranca, valor: valorParaCampo(parte) }] });
  }

  const etiqueta =
    escolha.decisao === "conciliar"
      ? "etq sucesso"
      : escolha.decisao === "ignorar"
        ? "etq"
        : "etq aviso";
  const classe =
    escolha.decisao === "conciliar"
      ? "entrada conciliar"
      : escolha.decisao === "ignorar"
        ? "entrada ignorada"
        : "entrada pendente";
  const pagador = pagadorAtual(entrada, escolha);
  const apelido =
    escolha.decisao === "conciliar" ? apelidoNovo(pagador, escolha.jogador, jogadoresPorId) : null;
  const distribuido = somaDasPartes(escolha);
  const sobra = valor - distribuido;

  return (
    <article
      className={classe}
      aria-labelledby={idRotulo}
      id={idDaEntrada(entrada.ref)}
      tabIndex={-1}
    >
      <div className="topo">
        <span className="lido" id={idRotulo}>
          {rotuloDaEntrada(lida, dataCurta)}
        </span>
        <span className={etiqueta}>{T.decisao[escolha.decisao]}</span>
      </div>

      {entrada.possivelRepeticao && (
        <div className="msg aviso" style={{ margin: "8px 0" }}>
          <p>
            <span className="etq aviso">{T.possivelRepeticaoEtq}</span>{" "}
            {T.possivelRepeticao(dataCurta(lida.data), reais(lida.valorCentavos))}
          </p>
        </div>
      )}

      {erros.length > 0 && (
        <ul className="msg-campo">
          {erros.map((erro) => (
            <li key={erro}>{erro}</li>
          ))}
        </ul>
      )}

      {escolha.correcao !== null && (
        <div className="linha-campos">
          <div className="campo">
            <label htmlFor={`${id}-data`}>{T.data}</label>
            <input
              id={`${id}-data`}
              type="date"
              value={escolha.correcao.data}
              aria-describedby={`${id}-data-lida`}
              onChange={(evento) => {
                if (escolha.correcao === null) return;
                mudar({ correcao: { ...escolha.correcao, data: evento.target.value } });
              }}
            />
            <span className="ajuda" id={`${id}-data-lida`}>
              {T.lido(dataCurta(lida.data))}
            </span>
          </div>
          <div className="campo">
            <label htmlFor={`${id}-valor`}>{T.valor}</label>
            <input
              id={`${id}-valor`}
              className="valor"
              inputMode="decimal"
              size={10}
              value={escolha.correcao.valor}
              aria-invalid={centavosDigitados(escolha.correcao.valor) === null}
              aria-describedby={`${id}-valor-lido`}
              onChange={(evento) => {
                if (escolha.correcao === null) return;
                mudar({ correcao: { ...escolha.correcao, valor: evento.target.value } });
              }}
            />
            <span className="ajuda" id={`${id}-valor-lido`}>
              {T.lido(reais(lida.valorCentavos))}
            </span>
          </div>
          <div className="campo">
            <label htmlFor={`${id}-pagador`}>{T.pagador}</label>
            <input
              id={`${id}-pagador`}
              value={escolha.correcao.pagador}
              aria-describedby={`${id}-pagador-lido`}
              onChange={(evento) => {
                if (escolha.correcao === null) return;
                mudar({ correcao: { ...escolha.correcao, pagador: evento.target.value } });
              }}
            />
            <span className="ajuda" id={`${id}-pagador-lido`}>
              {T.lido(lida.pagador ?? T.semPagador)}
            </span>
          </div>
        </div>
      )}

      {escolha.decisao !== "conciliar" && <Sugerido entrada={entrada} />}
      {sugestao.partes.length === 0 && escolha.decisao !== "ignorar" && (
        <p className="pequeno fraco">{T.semCobranca}</p>
      )}

      {escolha.decisao === "conciliar" && (
        <>
          <div className="linha-campos">
            {buscando ? (
              <BuscaDeJogador
                id={`${id}-jogador`}
                jogadores={jogadores}
                escolhido={escolha.jogador}
                aoEscolher={(jogador) => {
                  mudar({ jogador, buscando: true });
                }}
              />
            ) : (
              <div className="campo">
                <label htmlFor={`${id}-jogador`}>{T.jogadorPagador}</label>
                <select
                  id={`${id}-jogador`}
                  value={escolha.jogador === null ? "" : String(escolha.jogador.id)}
                  onChange={(evento) => {
                    const valorEscolhido = evento.target.value;
                    if (valorEscolhido === OUTRO) {
                      mudar({ jogador: null, buscando: true });
                      return;
                    }
                    const jogador = opcoes.find((opcao) => String(opcao.id) === valorEscolhido);
                    mudar({ jogador: jogador ?? null });
                  }}
                >
                  {escolha.jogador === null && <option value="">{T.escolhaJogador}</option>}
                  {opcoes.map((opcao) => (
                    <option key={opcao.id} value={String(opcao.id)}>
                      {opcao.nome}
                    </option>
                  ))}
                  <option value={OUTRO}>{T.outroJogador}</option>
                </select>
              </div>
            )}
          </div>
          {apelido !== null && escolha.jogador !== null && (
            <span className="nota">{T.apelidoNovo(apelido, escolha.jogador.nome)}</span>
          )}
          {escolha.partes.length > 0 && (
            <table className="partes">
              <thead>
                <tr>
                  <th scope="col">{T.colCobranca}</th>
                  <th scope="col" className="valor">
                    {T.colSaldo}
                  </th>
                  <th scope="col" className="valor">
                    {T.colParte}
                  </th>
                  <th scope="col">
                    <span className="so-leitor">{T.remover}</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {escolha.partes.map((parte, indice) => {
                  const idParte = `${id}-parte-${String(parte.cobranca.id)}`;
                  return (
                    <tr key={parte.cobranca.id}>
                      <td>
                        {cobrancaComDono(parte.cobranca)}
                        {escolha.jogador !== null &&
                          parte.cobranca.jogador.id !== escolha.jogador.id && (
                            <>
                              {" "}
                              <span className="etq">{T.outroJogadorEtq}</span>
                            </>
                          )}
                      </td>
                      <td className="valor">{reais(parte.cobranca.saldoCentavos)}</td>
                      <td className="valor">
                        <label className="so-leitor" htmlFor={idParte}>
                          {T.parte}
                        </label>
                        <input
                          id={idParte}
                          inputMode="decimal"
                          size={8}
                          value={parte.valor}
                          aria-invalid={centavosDigitados(parte.valor) === null}
                          onChange={(evento) => {
                            const partes = escolha.partes.map((outra, i) =>
                              i === indice ? { ...outra, valor: evento.target.value } : outra,
                            );
                            mudar({ partes });
                          }}
                        />
                      </td>
                      <td>
                        <button
                          className="btn link peq"
                          type="button"
                          onClick={() => {
                            mudar({ partes: escolha.partes.filter((_, i) => i !== indice) });
                          }}
                        >
                          {T.remover}
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          )}
          <p className="pequeno">{T.distribuicao(reais(distribuido), reais(valor))}</p>
          {escolha.partes.length > 0 && sobra > 0 && (
            <p className="msg-campo aviso">{T.sobra(reais(sobra))}</p>
          )}
          <AdicionarCobranca
            id={`${id}-adicionar`}
            pagador={escolha.jogador}
            jogadores={jogadores}
            ligadas={new Set(escolha.partes.map((parte) => parte.cobranca.id))}
            aoAdicionar={adicionarParte}
          />
        </>
      )}

      {escolha.decisao === "ignorar" && (
        <div className="campo">
          <label htmlFor={`${id}-motivo`}>{T.motivo}</label>
          <input
            id={`${id}-motivo`}
            value={escolha.motivo}
            maxLength={200}
            onChange={(evento) => {
              mudar({ motivo: evento.target.value });
            }}
          />
        </div>
      )}

      <div className="acoes">
        {escolha.decisao !== "conciliar" && sugestao.jogador !== null && (
          <button className="btn sec peq" type="button" onClick={aceitarSugestao}>
            {T.aceitarSugestao}
          </button>
        )}
        {escolha.decisao !== "conciliar" && (
          <button className="btn link peq" type="button" onClick={conciliar}>
            {T.conciliar}
          </button>
        )}
        {escolha.decisao !== "ignorar" && (
          <button
            className="btn link peq"
            type="button"
            onClick={() => {
              mudar({ decisao: "ignorar" });
            }}
          >
            {T.ignorar}
          </button>
        )}
        {escolha.decisao !== "pendente" && (
          <button
            className="btn link peq"
            type="button"
            onClick={() => {
              mudar({ decisao: "pendente" });
            }}
          >
            {T.deixarPendente}
          </button>
        )}
        {escolha.correcao === null && (
          <button
            className="btn link peq"
            type="button"
            onClick={() => {
              mudar({
                correcao: {
                  data: lida.data,
                  valor: valorParaCampo(lida.valorCentavos),
                  pagador: lida.pagador ?? "",
                },
              });
            }}
          >
            {T.corrigirDados}
          </button>
        )}
      </div>
    </article>
  );
}
