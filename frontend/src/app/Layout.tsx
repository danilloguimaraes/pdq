// Layout das telas autenticadas: menu lateral (06-ui, Menu lateral) e guarda de sessão (UC-01, RN-01, CA-04).
import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useRef } from "react";
import { NavLink, Outlet, useLocation, useNavigate } from "react-router";
import { requisitar } from "../api/cliente.ts";
import { ContadorDePendencias } from "../telas/t19-pendencias/ContadorDePendencias.tsx";
import { limparRascunhos } from "./rascunhos.ts";
import { erroDeSessao, usePermissao, useSessao } from "./sessao.ts";

const TEXTOS = {
  menu: "Menu principal",
  inicio: "Início",
  jogos: "Jogos",
  jogadores: "Jogadores",
  presencas: "Presenças",
  cobrancas: "Cobranças",
  mensalidades: "Mensalidades",
  extratos: "Extratos",
  pendencias: "Pendências",
  configuracoes: "Configurações",
  valores: "Valores e dias de jogo",
  locais: "Locais",
  usuarios: "Usuários",
  sair: "Sair",
  falha: "Não foi possível concluir agora. Tente de novo.",
} as const;

function Menu() {
  const navegar = useNavigate();
  const clienteDeConsultas = useQueryClient();

  async function sair(): Promise<void> {
    try {
      await requisitar("DELETE", "/api/sessao");
    } catch {
      // Sem sessão no servidor o resultado é o mesmo: a tela de entrada.
    }
    limparRascunhos();
    clienteDeConsultas.clear();
    await navegar("/entrar", { replace: true });
  }

  const jogos = usePermissao("JOGOS_CONSULTAR");
  const jogadores = usePermissao("JOGADORES_CONSULTAR");
  const cobrancas = usePermissao("COBRANCAS_CONSULTAR");
  const mensalidades = usePermissao("COBRANCAS_GERIR");
  const extratos = usePermissao("EXTRATOS_GERIR");
  const pendencias = usePermissao("PENDENCIAS_GERIR");
  const valores = usePermissao("CONFIGURACOES_GERIR");
  const locais = usePermissao("LOCAIS_CONSULTAR");
  const usuarios = usePermissao("USUARIOS_GERIR");

  return (
    <nav className="menu" aria-label={TEXTOS.menu}>
      <div className="marca">PDQ</div>
      <NavLink to="/" end>
        {TEXTOS.inicio}
      </NavLink>
      {jogos && <NavLink to="/jogos">{TEXTOS.jogos}</NavLink>}
      {jogadores && <NavLink to="/jogadores">{TEXTOS.jogadores}</NavLink>}
      {jogadores && <NavLink to="/presencas">{TEXTOS.presencas}</NavLink>}
      {cobrancas && <NavLink to="/cobrancas">{TEXTOS.cobrancas}</NavLink>}
      {mensalidades && <NavLink to="/mensalidades">{TEXTOS.mensalidades}</NavLink>}
      {extratos && <NavLink to="/extratos">{TEXTOS.extratos}</NavLink>}
      {pendencias && (
        <NavLink to="/pendencias">
          {TEXTOS.pendencias}
          <ContadorDePendencias />
        </NavLink>
      )}
      {(valores || locais) && (
        <>
          <span className="grupo">{TEXTOS.configuracoes}</span>
          <div className="sub">
            {valores && <NavLink to="/configuracoes/valores">{TEXTOS.valores}</NavLink>}
            {locais && <NavLink to="/configuracoes/locais">{TEXTOS.locais}</NavLink>}
          </div>
        </>
      )}
      {usuarios && <NavLink to="/usuarios">{TEXTOS.usuarios}</NavLink>}
      <button
        className="sair"
        type="button"
        onClick={() => {
          void sair();
        }}
      >
        {TEXTOS.sair}
      </button>
    </nav>
  );
}

export function Layout() {
  const sessao = useSessao();
  const local = useLocation();
  const primeiraVisita = useRef(true);
  const { refetch } = sessao;

  // A cada troca de tela a sessão é conferida de novo: vencida, a próxima ação leva a T-01 (E2).
  useEffect(() => {
    if (primeiraVisita.current) {
      primeiraVisita.current = false;
      return;
    }
    void refetch();
  }, [local.key, refetch]);

  if (sessao.data === undefined) {
    if (sessao.isError && erroDeSessao(sessao.error) === null) {
      return (
        <main>
          <div className="msg erro" role="alert">
            {TEXTOS.falha}
          </div>
        </main>
      );
    }
    return null;
  }

  return (
    <div className="app">
      <Menu />
      <main>
        <Outlet />
      </main>
    </div>
  );
}
