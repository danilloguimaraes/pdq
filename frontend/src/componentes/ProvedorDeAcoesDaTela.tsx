// Lugar da tela para o diálogo e a mensagem de resultado das ações de linha (ver acoesDaTela.ts).
import { useMemo, useState, type ReactNode } from "react";
import { ContextoDeAcoes, type Aviso } from "./acoesDaTela.ts";

export function ProvedorDeAcoesDaTela({ children }: { children: ReactNode }) {
  const [aviso, setAviso] = useState<Aviso | null>(null);
  const [dialogo, setDialogo] = useState<ReactNode>(null);
  const acoes = useMemo(() => ({ mostrar: setDialogo, avisar: setAviso }), []);
  return (
    <ContextoDeAcoes.Provider value={acoes}>
      {aviso !== null && (
        <div
          className={aviso.erro ? "msg erro" : "msg sucesso"}
          role={aviso.erro ? "alert" : "status"}
        >
          {aviso.texto}
        </div>
      )}
      {dialogo}
      {children}
    </ContextoDeAcoes.Provider>
  );
}
