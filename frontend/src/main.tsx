import { MutationCache, QueryCache, QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { RouterProvider } from "react-router";
import { ErroDaApi } from "./api/cliente.ts";
import { roteador } from "./app/rotas.tsx";
import { aoPerderSessao } from "./app/sessao.ts";
import "./estilo.css";

const elemento = document.getElementById("raiz");
if (!elemento) {
  throw new Error("Elemento #raiz não encontrado.");
}

const clienteDeConsultas: QueryClient = new QueryClient({
  queryCache: new QueryCache({
    onError: (erro) => {
      aoPerderSessao(erro, roteador, clienteDeConsultas);
    },
  }),
  mutationCache: new MutationCache({
    onError: (erro) => {
      aoPerderSessao(erro, roteador, clienteDeConsultas);
    },
  }),
  defaultOptions: {
    queries: {
      // Só ação do organizador gera chamada: sem isso, voltar o foco à aba já contaria como atividade e
      // poderia encerrar a sessão sem que ele tenha feito nada (ADR-07).
      refetchOnWindowFocus: false,
      refetchOnReconnect: false,
      // Erro de regra ou de sessão (4xx) não melhora com nova tentativa.
      retry: (tentativas, erro) =>
        !(erro instanceof ErroDaApi && erro.problema.status < 500) && tentativas < 1,
    },
  },
});

createRoot(elemento).render(
  <StrictMode>
    <QueryClientProvider client={clienteDeConsultas}>
      <RouterProvider router={roteador} />
    </QueryClientProvider>
  </StrictMode>,
);
