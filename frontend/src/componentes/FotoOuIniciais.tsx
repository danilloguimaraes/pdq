// Foto do jogador ou, sem foto, as iniciais (RN-77; 06-ui, "Foto do jogador"): 32 px na lista, 96 px no perfil.
// Na lista é decorativa (o nome está ao lado); no perfil o texto alternativo é o nome.

interface Propriedades {
  nome: string;
  iniciais: string;
  url: string | null;
  grande?: boolean;
  decorativa?: boolean;
}

export function FotoOuIniciais({
  nome,
  iniciais,
  url,
  grande = false,
  decorativa = false,
}: Propriedades) {
  const classe = grande ? "avatar grande" : "avatar";
  if (url !== null) {
    return <img className={classe} src={url} alt={decorativa ? "" : nome} />;
  }
  if (decorativa) {
    return (
      <span className={classe} aria-hidden="true">
        {iniciais}
      </span>
    );
  }
  return (
    <span className={classe} role="img" aria-label={nome}>
      {iniciais}
    </span>
  );
}
