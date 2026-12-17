// Formulário de edição de T-05b (UC-03 A4, E1, E3, E5; CA-129, CA-134). Grava nome, endereço, contatos e
// observações de uma vez (CT-API-46). Campo recusado fica marcado; nada é salvo.
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useEffect, useId, useRef, useState } from "react";
import { ErroDaApi } from "../../api/cliente.ts";
import {
  CAMPOS_DE_CONTATO_DO_LOCAL,
  CHAVE_LOCAIS,
  alterarPerfil,
  chaveDoLocal,
  type CampoDeContatoDoLocal,
  type Local,
  type PerfilDoLocal,
} from "../../api/locais.ts";
import { AreaDeTexto } from "../../componentes/AreaDeTexto.tsx";
import { CampoDeTexto } from "../../componentes/CampoDeTexto.tsx";
import { erroDoNome } from "../t05-locais/erros.ts";
import {
  AJUDAS_DE_CONTATO_DO_LOCAL,
  CONTATO_DO_LOCAL_INVALIDO,
  ROTULOS_DE_CONTATO_DO_LOCAL,
  TEXTOS_LOCAL as T,
  TIPO_DO_CAMPO_DE_CONTATO_DO_LOCAL,
} from "../t05-locais/textos.ts";

const LIMITES: Record<string, number> = {
  endereco: 500,
  observacoes: 2000,
  "contatos.email": 254,
  "contatos.site": 254,
};

interface ErrosDoPerfil {
  nome?: string;
  endereco?: string;
  observacoes?: string;
  contatos: Partial<Record<CampoDeContatoDoLocal, string>>;
}

function valoresDe(local: Local): PerfilDoLocal {
  return {
    nome: local.nome,
    endereco: local.endereco ?? "",
    contatos: {
      telefone: local.contatos.telefone?.exibicao ?? "",
      whatsapp: local.contatos.whatsapp?.exibicao ?? "",
      email: local.contatos.email?.valor ?? "",
      site: local.contatos.site?.valor ?? "",
      instagram: local.contatos.instagram?.exibicao ?? "",
    },
    observacoes: local.observacoes ?? "",
  };
}

/** Erros de campo do perfil; nulo quando o erro não aponta campo (falha do servidor). */
function errosDoPerfil(erro: unknown): ErrosDoPerfil | null {
  if (!(erro instanceof ErroDaApi)) return null;
  const erros: ErrosDoPerfil = { contatos: {} };
  const doNome = erroDoNome(erro);
  let algum = false;
  if (doNome !== null) {
    erros.nome = doNome;
    algum = true;
  }
  for (const { campo, codigo } of erro.problema.campos ?? []) {
    const longo = codigo === "texto_longo" ? T.textoLongo(LIMITES[campo] ?? 0) : null;
    if (campo === "endereco" && longo !== null) {
      erros.endereco = longo;
      algum = true;
    } else if (campo === "observacoes" && longo !== null) {
      erros.observacoes = longo;
      algum = true;
    } else if (campo.startsWith("contatos.")) {
      const nome = campo.slice("contatos.".length) as CampoDeContatoDoLocal;
      if ((CAMPOS_DE_CONTATO_DO_LOCAL as readonly string[]).includes(nome)) {
        erros.contatos[nome] = longo ?? CONTATO_DO_LOCAL_INVALIDO[nome];
        algum = true;
      }
    }
  }
  return algum ? erros : null;
}

export function FormularioDoPerfil({
  local,
  aoSalvar,
  aoCancelar,
}: {
  local: Local;
  aoSalvar: () => void;
  aoCancelar: () => void;
}) {
  const clienteDeConsultas = useQueryClient();
  const idTitulo = useId();
  const [valores, setValores] = useState<PerfilDoLocal>(() => valoresDe(local));
  const [erros, setErros] = useState<ErrosDoPerfil>({ contatos: {} });
  const [alerta, setAlerta] = useState<string | null>(null);
  const caixaDeAlerta = useRef<HTMLDivElement>(null);
  const primeiroCampo = useRef<HTMLInputElement>(null);
  const gravacao = useMutation({
    mutationFn: (perfil: PerfilDoLocal) => alterarPerfil(local.id, perfil),
  });

  useEffect(() => {
    primeiroCampo.current?.focus();
  }, []);

  async function salvar(): Promise<void> {
    setErros({ contatos: {} });
    setAlerta(null);
    try {
      const atualizado = await gravacao.mutateAsync(valores);
      clienteDeConsultas.setQueryData(chaveDoLocal(local.id), atualizado);
      void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_LOCAIS });
      aoSalvar();
    } catch (falha) {
      const deCampo = errosDoPerfil(falha);
      setErros(deCampo ?? { contatos: {} });
      setAlerta(deCampo === null ? T.falhaAoSalvar : T.camposInvalidos);
      requestAnimationFrame(() => caixaDeAlerta.current?.focus());
    }
  }

  function mudarContato(campo: CampoDeContatoDoLocal, valor: string): void {
    setValores({ ...valores, contatos: { ...valores.contatos, [campo]: valor } });
  }

  return (
    <form
      className="cartao"
      style={{ maxWidth: "720px" }}
      aria-labelledby={idTitulo}
      noValidate
      onSubmit={(evento) => {
        evento.preventDefault();
        void salvar();
      }}
    >
      <h2 id={idTitulo}>{T.dadosDoLocal}</h2>
      {alerta !== null && (
        <div className="msg erro" role="alert" tabIndex={-1} ref={caixaDeAlerta}>
          {alerta}
        </div>
      )}
      <CampoDeTexto
        rotulo={T.nome}
        valor={valores.nome}
        erro={erros.nome}
        refCampo={primeiroCampo}
        aoMudar={(nome) => {
          setValores({ ...valores, nome });
        }}
      />
      <fieldset>
        <legend>{T.endereco}</legend>
        <AreaDeTexto
          rotulo={T.endereco}
          valor={valores.endereco}
          ajuda={T.ajudaEndereco}
          erro={erros.endereco}
          aoMudar={(endereco) => {
            setValores({ ...valores, endereco });
          }}
        />
      </fieldset>
      <fieldset>
        <legend>{T.contatos}</legend>
        <p className="ajuda pequeno fraco">{T.ajudaContatos}</p>
        {CAMPOS_DE_CONTATO_DO_LOCAL.map((campo) => (
          <CampoDeTexto
            key={campo}
            rotulo={ROTULOS_DE_CONTATO_DO_LOCAL[campo]}
            tipo={TIPO_DO_CAMPO_DE_CONTATO_DO_LOCAL[campo]}
            valor={valores.contatos[campo]}
            ajuda={AJUDAS_DE_CONTATO_DO_LOCAL[campo]}
            erro={erros.contatos[campo]}
            {...(campo === "telefone" ? { autoComplete: "tel" } : {})}
            {...(campo === "email" ? { autoComplete: "email" } : {})}
            aoMudar={(valor) => {
              mudarContato(campo, valor);
            }}
          />
        ))}
      </fieldset>
      <AreaDeTexto
        rotulo={T.observacoes}
        valor={valores.observacoes}
        ajuda={T.opcional}
        erro={erros.observacoes}
        linhas={4}
        aoMudar={(observacoes) => {
          setValores({ ...valores, observacoes });
        }}
      />
      <div className="acoes">
        <button className="btn" type="submit" disabled={gravacao.isPending}>
          {gravacao.isPending ? (
            <>
              <span className="giro" aria-hidden="true"></span> {T.salvando}
            </>
          ) : (
            T.salvar
          )}
        </button>
        <button
          className="btn link"
          type="button"
          disabled={gravacao.isPending}
          onClick={aoCancelar}
        >
          {T.cancelar}
        </button>
      </div>
    </form>
  );
}
