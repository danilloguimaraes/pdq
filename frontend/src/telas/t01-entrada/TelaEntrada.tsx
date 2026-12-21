// T-01 Entrada (UC-01, CA-01 a CA-03, E2; protótipo t01-entrada.html). "Entrar com Google": o navegador vai ao Google
// e volta para cá com ?google=ok (sessão aberta) ou ?erro=<motivo> (ADR-07).
import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useRef, useState } from "react";
import { useLocation, useNavigate, useSearchParams } from "react-router";
import { limparRascunhos } from "../../app/rascunhos.ts";
import {
  buscarSessao,
  CHAVE_SESSAO,
  destinoDepoisDeEntrar,
  type EstadoDaEntrada,
} from "../../app/sessao.ts";

const TEXTOS = {
  titulo: "Entrar no PDQ",
  entrarComGoogle: "Entrar com Google",
  entrando: "Entrando…",
  expirou: "Sua sessão expirou. Entre de novo.",
  falha: "Não foi possível entrar agora. Tente de novo.",
  naoCadastrado:
    "Esta conta Google não está cadastrada no PDQ. Peça ao administrador para cadastrar o seu e-mail.",
  inativo: "Seu acesso está desativado. Fale com o administrador.",
  contaDiferente: "Este e-mail está ligado a outra conta Google.",
} as const;

/** Onde guardar a tela pedida enquanto o navegador visita o Google. */
const CHAVE_RETORNO = "pdq.retorno";

function mensagemDoErro(codigo: string | null): string | null {
  switch (codigo) {
    case null:
      return null;
    case "nao_cadastrado":
      return TEXTOS.naoCadastrado;
    case "inativo":
      return TEXTOS.inativo;
    case "conta_diferente":
      return TEXTOS.contaDiferente;
    default:
      return TEXTOS.falha;
  }
}

export function TelaEntrada() {
  const [parametros] = useSearchParams();
  const local = useLocation();
  const navegar = useNavigate();
  const clienteDeConsultas = useQueryClient();
  const voltouDoGoogle = parametros.get("google") === "ok";
  const veioDeSessaoExpirada = (local.state as EstadoDaEntrada | null)?.expirou === true;
  const [erro, setErro] = useState<string | null>(mensagemDoErro(parametros.get("erro")));
  const [entrando, setEntrando] = useState(voltouDoGoogle);
  const concluindo = useRef(false);

  // A volta do Google já trouxe a sessão aberta: carrega-a e segue para a tela pedida (A2).
  useEffect(() => {
    if (!voltouDoGoogle || concluindo.current) {
      return;
    }
    concluindo.current = true;
    void (async () => {
      try {
        clienteDeConsultas.clear();
        await clienteDeConsultas.query({ queryKey: CHAVE_SESSAO, queryFn: buscarSessao });
        const retorno = window.sessionStorage.getItem(CHAVE_RETORNO);
        window.sessionStorage.removeItem(CHAVE_RETORNO);
        if (retorno === null) {
          // Entrada sem tela pedida: nenhuma conferência a restaurar (ADR-07; o rascunho só volta com o retorno).
          limparRascunhos();
        }
        await navegar(destinoDepoisDeEntrar(retorno), { replace: true });
      } catch {
        setErro(TEXTOS.falha);
        setEntrando(false);
      }
    })();
  }, [voltouDoGoogle, clienteDeConsultas, navegar]);

  function entrarComGoogle(): void {
    setEntrando(true);
    const retorno = parametros.get("retorno");
    if (retorno === null) {
      window.sessionStorage.removeItem(CHAVE_RETORNO);
    } else {
      window.sessionStorage.setItem(CHAVE_RETORNO, retorno);
    }
    window.location.assign("/oauth2/authorization/google");
  }

  return (
    <div className="pagina-entrada">
      <main>
        <div className="caixa-entrada">
          <div className="marca" aria-hidden="true">
            PDQ
          </div>
          <div className="cartao">
            <h1 className="titulo-entrada">{TEXTOS.titulo}</h1>
            {erro !== null && (
              <div className="msg erro" role="alert">
                {erro}
              </div>
            )}
            {veioDeSessaoExpirada && erro === null && (
              <div className="msg aviso" role="status">
                {TEXTOS.expirou}
              </div>
            )}
            <button className="btn" type="button" disabled={entrando} onClick={entrarComGoogle}>
              {entrando ? (
                <>
                  <span className="giro" aria-hidden="true" /> {TEXTOS.entrando}
                </>
              ) : (
                TEXTOS.entrarComGoogle
              )}
            </button>
          </div>
        </div>
      </main>
    </div>
  );
}
