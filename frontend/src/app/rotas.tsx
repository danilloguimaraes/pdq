import { createBrowserRouter } from "react-router";
import { TelaEntrada } from "../telas/t01-entrada/TelaEntrada.tsx";
import { TelaJogadores } from "../telas/t03-jogadores/TelaJogadores.tsx";
import { TelaJogador } from "../telas/t04-jogador/TelaJogador.tsx";
import { TelaNovoJogador } from "../telas/t04-jogador/TelaNovoJogador.tsx";
import { TelaLocais } from "../telas/t05-locais/TelaLocais.tsx";
import { TelaLocal } from "../telas/t05b-local/TelaLocal.tsx";
import { TelaJogos } from "../telas/t06-jogos/TelaJogos.tsx";
import { TelaJogo } from "../telas/t08-jogo/TelaJogo.tsx";
import { TelaLista } from "../telas/t09-lista-do-jogo/TelaLista.tsx";
import { TelaResumoLista } from "../telas/t10-resumo-lista/TelaResumoLista.tsx";
import { TelaValores } from "../telas/t11-valores/TelaValores.tsx";
import { TelaMensalidades } from "../telas/t12-mensalidades/TelaMensalidades.tsx";
import { TelaCobrancas } from "../telas/t13-cobrancas/TelaCobrancas.tsx";
import { TelaCobrancasDoJogador } from "../telas/t15-cobrancas-jogador/TelaCobrancasDoJogador.tsx";
import { TelaConciliacao } from "../telas/t17-conciliacao/TelaConciliacao.tsx";
import { TelaExtratos } from "../telas/t16-extratos/TelaExtratos.tsx";
import { TelaPendencias } from "../telas/t19-pendencias/TelaPendencias.tsx";
import { TelaPresencas } from "../telas/t20-presencas/TelaPresencas.tsx";
import { TelaResumoConciliacao } from "../telas/t18-resumo-conciliacao/TelaResumoConciliacao.tsx";
import { TelaUsuarios } from "../telas/t21-usuarios/TelaUsuarios.tsx";
import { Inicio } from "./Inicio.tsx";
import { Layout } from "./Layout.tsx";
import { TelaPendente } from "./TelaPendente.tsx";

// Rotas da SPA (07, catálogo de telas). T-01 fica fora do layout; as outras exigem sessão (RN-01).
// Cada tela ainda pendente entra com a fatia do seu caso de uso, no lugar de TelaPendente.
export const roteador = createBrowserRouter([
  { path: "/entrar", element: <TelaEntrada /> },
  {
    path: "/",
    element: <Layout />,
    children: [
      { index: true, element: <Inicio /> },
      { path: "jogadores", element: <TelaJogadores /> },
      { path: "jogadores/novo", element: <TelaNovoJogador /> },
      { path: "jogadores/:id", element: <TelaJogador /> },
      { path: "jogadores/:id/cobrancas", element: <TelaCobrancasDoJogador /> },
      { path: "jogadores/:id/presencas", element: <TelaPresencas /> },
      { path: "configuracoes/locais", element: <TelaLocais /> },
      { path: "configuracoes/locais/:id", element: <TelaLocal /> },
      { path: "configuracoes/valores", element: <TelaValores /> },
      { path: "jogos", element: <TelaJogos /> },
      { path: "jogos/:id", element: <TelaJogo /> },
      { path: "jogos/:id/lista", element: <TelaLista /> },
      { path: "jogos/:id/lista/resumo", element: <TelaResumoLista /> },
      { path: "mensalidades", element: <TelaMensalidades /> },
      { path: "cobrancas", element: <TelaCobrancas /> },
      { path: "extratos", element: <TelaExtratos /> },
      { path: "extratos/:id/conciliacao", element: <TelaConciliacao /> },
      { path: "extratos/:id/conciliacao/resumo", element: <TelaResumoConciliacao /> },
      { path: "pendencias", element: <TelaPendencias /> },
      { path: "presencas", element: <TelaPresencas /> },
      { path: "usuarios", element: <TelaUsuarios /> },
      { path: "*", element: <TelaPendente titulo="Página não encontrada" /> },
    ],
  },
]);
