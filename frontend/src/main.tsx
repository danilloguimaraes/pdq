import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { RouterProvider } from "react-router";
import { roteador } from "./app/rotas.tsx";

const elemento = document.getElementById("raiz");
if (!elemento) {
  throw new Error("Elemento #raiz não encontrado.");
}

const clienteDeConsultas = new QueryClient();

createRoot(elemento).render(
  <StrictMode>
    <QueryClientProvider client={clienteDeConsultas}>
      <RouterProvider router={roteador} />
    </QueryClientProvider>
  </StrictMode>,
);
