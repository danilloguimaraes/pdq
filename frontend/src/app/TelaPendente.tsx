// Tela ainda não entregue: só o título, sem dado nenhum. Cada fatia de caso de uso troca pela tela real.

export function TelaPendente({ titulo }: { titulo: string }) {
  return (
    <div className="cabecalho">
      <div>
        <h1>{titulo}</h1>
        <p className="sub">Tela em preparação.</p>
      </div>
    </div>
  );
}
