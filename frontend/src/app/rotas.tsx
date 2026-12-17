import { createBrowserRouter } from "react-router";
import { Layout } from "./Layout.tsx";

// Rotas da SPA (07, catálogo de telas). Cada tela entra com a fatia do seu caso de uso.
export const roteador = createBrowserRouter([
  {
    path: "/",
    element: <Layout />,
    children: [],
  },
]);
