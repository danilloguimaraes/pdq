// T-01 Entrada (UC-01, CA-01 a CA-03, E2; protótipo t01-entrada.html).
import { useQueryClient } from "@tanstack/react-query";
import { useId, useRef, useState, type SyntheticEvent } from "react";
import { useLocation, useNavigate, useSearchParams } from "react-router";
import { ErroDaApi, requisitar } from "../../api/cliente.ts";
import { limparRascunhos } from "../../app/rascunhos.ts";
import {
  buscarSessao,
  CHAVE_SESSAO,
  destinoDepoisDeEntrar,
  type EstadoDaEntrada,
} from "../../app/sessao.ts";

const TEXTOS = {
  titulo: "Entrar no PDQ",
  usuario: "Usuário",
  senha: "Senha",
  entrar: "Entrar",
  entrando: "Entrando…",
  invalido: "Usuário ou senha inválidos.",
  expirou: "Sua sessão expirou. Entre de novo.",
  falha: "Não foi possível entrar agora. Tente de novo.",
} as const;

export function TelaEntrada() {
  const [parametros] = useSearchParams();
  const local = useLocation();
  const navegar = useNavigate();
  const clienteDeConsultas = useQueryClient();
  const idUsuario = useId();
  const idSenha = useId();
  const campoSenha = useRef<HTMLInputElement>(null);

  const veioDeSessaoExpirada = (local.state as EstadoDaEntrada | null)?.expirou === true;
  const [mostrarExpirou, setMostrarExpirou] = useState(veioDeSessaoExpirada);
  const [usuario, setUsuario] = useState("");
  const [senha, setSenha] = useState("");
  const [erro, setErro] = useState<string | null>(null);
  const [entrando, setEntrando] = useState(false);

  async function entrar(evento: SyntheticEvent<HTMLFormElement>): Promise<void> {
    evento.preventDefault();
    setEntrando(true);
    setErro(null);
    try {
      await requisitar("POST", "/api/sessao", { login: usuario, senha });
      clienteDeConsultas.clear();
      await clienteDeConsultas.query({ queryKey: CHAVE_SESSAO, queryFn: buscarSessao });
      const retorno = parametros.get("retorno");
      if (retorno === null) {
        // Entrada sem tela pedida: nenhuma conferência a restaurar (ADR-07; o rascunho só volta com o retorno).
        limparRascunhos();
      }
      await navegar(destinoDepoisDeEntrar(retorno), { replace: true });
    } catch (falha) {
      const invalido =
        falha instanceof ErroDaApi && falha.problema.codigo === "credenciais_invalidas";
      setMostrarExpirou(false);
      setErro(invalido ? TEXTOS.invalido : TEXTOS.falha);
      setSenha("");
      setEntrando(false);
      campoSenha.current?.focus();
    }
  }

  return (
    <div className="pagina-entrada">
      <main>
        <div className="caixa-entrada">
          <div className="marca" aria-hidden="true">
            PDQ
          </div>
          <form
            className="cartao"
            onSubmit={(evento) => {
              void entrar(evento);
            }}
          >
            <h1 className="titulo-entrada">{TEXTOS.titulo}</h1>
            {erro !== null && (
              <div className="msg erro" role="alert">
                {erro}
              </div>
            )}
            {mostrarExpirou && erro === null && (
              <div className="msg aviso" role="status">
                {TEXTOS.expirou}
              </div>
            )}
            <div className="campo">
              <label htmlFor={idUsuario}>{TEXTOS.usuario}</label>
              <input
                id={idUsuario}
                name="usuario"
                autoComplete="username"
                autoFocus
                required
                value={usuario}
                readOnly={entrando}
                onChange={(evento) => {
                  setUsuario(evento.target.value);
                }}
              />
            </div>
            <div className="campo">
              <label htmlFor={idSenha}>{TEXTOS.senha}</label>
              <input
                id={idSenha}
                ref={campoSenha}
                name="senha"
                type="password"
                autoComplete="current-password"
                required
                value={senha}
                readOnly={entrando}
                onChange={(evento) => {
                  setSenha(evento.target.value);
                }}
              />
            </div>
            <button className="btn" type="submit" disabled={entrando}>
              {entrando ? (
                <>
                  <span className="giro" aria-hidden="true" /> {TEXTOS.entrando}
                </>
              ) : (
                TEXTOS.entrar
              )}
            </button>
          </form>
        </div>
      </main>
    </div>
  );
}
