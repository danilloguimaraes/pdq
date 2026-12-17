// Contador de pendências abertas no menu "Pendências" (05-ux, UC-13 passo 1; CT-API-31, contagem). Conferido de
// novo a cada troca de tela; some quando não há pendência aberta.
import { useQuery } from "@tanstack/react-query";
import { useEffect, useRef } from "react";
import { useLocation } from "react-router";
import { buscarContagem, CHAVE_CONTAGEM } from "../../api/pendencias.ts";
import { TEXTOS_PENDENCIAS as T } from "./textos.ts";

export function ContadorDePendencias() {
  const local = useLocation();
  const primeiraVisita = useRef(true);
  const { data, refetch } = useQuery({ queryKey: CHAVE_CONTAGEM, queryFn: buscarContagem });

  useEffect(() => {
    if (primeiraVisita.current) {
      primeiraVisita.current = false;
      return;
    }
    void refetch();
  }, [local.key, refetch]);

  if (data === undefined || data.abertas === 0) {
    return null;
  }
  return (
    <>
      {" "}
      <span className="contador" aria-label={T.menuContador(data.abertas)}>
        {data.abertas}
      </span>
    </>
  );
}
