// LLM falso (C-16, ADR-10): imita o endpoint de mensagens do provedor (POST /v1/messages).
// API e controle em portas separadas. "Fora do ar" fecha a porta da API (conexão recusada de verdade).
//
// Controle:
//   PUT    /roteiro    {porConteudo?: {<sha256>: Resposta}, sequencia?: Resposta[]}
//   PUT    /modo       {modo: "normal"|"fora_do_ar"|"lento"|"resposta_invalida", atrasoMs?}
//   GET    /chamadas   -> Chamada[]
//   DELETE /chamadas
//   POST   /reiniciar  (modo normal, roteiro vazio, sem chamadas)
//   GET    /saude
//
// O roteiro casa pelo SHA-256 do conteúdo enviado: o texto da lista (UTF-8) ou os bytes do arquivo
// (bloco document ou image em base64). Sem casamento, usa a próxima resposta da sequência.
import { createHash } from "node:crypto";
import { createServer, type IncomingMessage, type Server, type ServerResponse } from "node:http";

export type Modo = "normal" | "fora_do_ar" | "lento" | "resposta_invalida";

export interface Resposta {
  /** Objeto devolvido como JSON no bloco de texto (saída estruturada). */
  saida?: unknown;
  /** Texto devolvido como está no bloco de texto. */
  texto?: string;
  /** Motivo de parada (padrão "end_turn"). */
  stopReason?: string;
  /** Status HTTP de erro do provedor (ex.: 429, 500, 529). Quando presente, devolve o erro. */
  status?: number;
}

export interface Roteiro {
  porConteudo?: Record<string, Resposta>;
  sequencia?: Resposta[];
}

export interface Chamada {
  em: string;
  metodo: string;
  caminho: string;
  cabecalhos: Record<string, string>;
  corpo: unknown;
  sha256: string | null;
}

export interface OpcoesLlmFalso {
  host: string;
  portaApi: number;
  portaControle: number;
}

export interface LlmFalso {
  encerrar(): Promise<void>;
}

const ATRASO_PADRAO_MS = 30_000;

function lerCorpo(pedido: IncomingMessage): Promise<string> {
  return new Promise((pronto, falha) => {
    const partes: Buffer[] = [];
    pedido.on("data", (parte: Buffer) => partes.push(parte));
    pedido.on("end", () => {
      pronto(Buffer.concat(partes).toString("utf8"));
    });
    pedido.on("error", falha);
  });
}

function responderJson(resposta: ServerResponse, status: number, corpo: unknown): void {
  const texto = JSON.stringify(corpo);
  resposta.writeHead(status, {
    "Content-Type": "application/json",
    "Content-Length": Buffer.byteLength(texto),
  });
  resposta.end(texto);
}

function ehObjeto(valor: unknown): valor is Record<string, unknown> {
  return typeof valor === "object" && valor !== null && !Array.isArray(valor);
}

/** SHA-256 do conteúdo do usuário: texto da lista ou bytes do arquivo. */
export function sha256DoConteudo(corpo: unknown): string | null {
  if (!ehObjeto(corpo) || !Array.isArray(corpo.messages)) {
    return null;
  }
  for (const mensagem of corpo.messages as unknown[]) {
    if (!ehObjeto(mensagem) || mensagem.role !== "user") {
      continue;
    }
    const conteudo = mensagem.content;
    if (typeof conteudo === "string") {
      return createHash("sha256").update(conteudo, "utf8").digest("hex");
    }
    if (!Array.isArray(conteudo)) {
      continue;
    }
    for (const bloco of conteudo as unknown[]) {
      if (!ehObjeto(bloco)) {
        continue;
      }
      if (bloco.type === "text" && typeof bloco.text === "string") {
        return createHash("sha256").update(bloco.text, "utf8").digest("hex");
      }
      const fonte = bloco.source;
      if (
        (bloco.type === "document" || bloco.type === "image") &&
        ehObjeto(fonte) &&
        typeof fonte.data === "string"
      ) {
        return createHash("sha256").update(Buffer.from(fonte.data, "base64")).digest("hex");
      }
    }
  }
  return null;
}

function mensagemDoProvedor(modelo: string, texto: string, stopReason: string): unknown {
  return {
    id: `msg_falso_${Date.now().toString(36)}`,
    type: "message",
    role: "assistant",
    model: modelo,
    content: [{ type: "text", text: texto }],
    stop_reason: stopReason,
    stop_sequence: null,
    usage: { input_tokens: 1, output_tokens: 1 },
  };
}

function erroDoProvedor(status: number, mensagem: string): unknown {
  const tipo =
    status === 429
      ? "rate_limit_error"
      : status === 529
        ? "overloaded_error"
        : status >= 500
          ? "api_error"
          : "invalid_request_error";
  return { type: "error", error: { type: tipo, message: mensagem } };
}

function ouvir(servidor: Server, porta: number, host: string): Promise<void> {
  return new Promise((pronto, falha) => {
    servidor.once("error", falha);
    servidor.listen(porta, host, () => {
      servidor.off("error", falha);
      pronto();
    });
  });
}

function fechar(servidor: Server): Promise<void> {
  return new Promise((pronto) => {
    if (!servidor.listening) {
      pronto();
      return;
    }
    servidor.close(() => {
      pronto();
    });
    servidor.closeAllConnections();
  });
}

export async function iniciarLlmFalso(opcoes: OpcoesLlmFalso): Promise<LlmFalso> {
  let modo: Modo = "normal";
  let atrasoMs = ATRASO_PADRAO_MS;
  let roteiro: Roteiro = {};
  let chamadas: Chamada[] = [];
  const esperas = new Set<NodeJS.Timeout>();

  function proximaResposta(sha256: string | null): Resposta | undefined {
    if (sha256 !== null) {
      const porConteudo = roteiro.porConteudo?.[sha256];
      if (porConteudo !== undefined) {
        return porConteudo;
      }
    }
    return roteiro.sequencia?.shift();
  }

  async function atenderApi(pedido: IncomingMessage, resposta: ServerResponse): Promise<void> {
    const texto = await lerCorpo(pedido);
    let corpo: unknown = texto;
    try {
      corpo = JSON.parse(texto);
    } catch {
      // Corpo que não é JSON fica registrado como texto.
    }
    const sha256 = sha256DoConteudo(corpo);
    const cabecalhos: Record<string, string> = {};
    for (const [nome, valor] of Object.entries(pedido.headers)) {
      if (nome !== "x-api-key" && valor !== undefined) {
        cabecalhos[nome] = Array.isArray(valor) ? valor.join(", ") : valor;
      }
    }
    chamadas.push({
      em: new Date().toISOString(),
      metodo: pedido.method ?? "",
      caminho: pedido.url ?? "",
      cabecalhos,
      corpo,
      sha256,
    });

    if (pedido.method !== "POST" || !(pedido.url ?? "").startsWith("/v1/messages")) {
      responderJson(resposta, 404, erroDoProvedor(404, "rota não existe no LLM falso"));
      return;
    }

    if (modo === "lento") {
      await new Promise<void>((pronto) => {
        const espera = setTimeout(() => {
          esperas.delete(espera);
          pronto();
        }, atrasoMs);
        esperas.add(espera);
      });
      if (resposta.destroyed) {
        return;
      }
    }

    const modelo = ehObjeto(corpo) && typeof corpo.model === "string" ? corpo.model : "";
    if (modo === "resposta_invalida") {
      responderJson(resposta, 200, mensagemDoProvedor(modelo, "isto não é JSON", "end_turn"));
      return;
    }

    const roteirizada = proximaResposta(sha256);
    if (roteirizada === undefined) {
      responderJson(resposta, 500, erroDoProvedor(500, "sem resposta roteirizada"));
      return;
    }
    if (roteirizada.status !== undefined && roteirizada.status >= 400) {
      responderJson(
        resposta,
        roteirizada.status,
        erroDoProvedor(roteirizada.status, "erro roteirizado"),
      );
      return;
    }
    const saida =
      roteirizada.texto ??
      (roteirizada.saida === undefined ? "" : JSON.stringify(roteirizada.saida));
    responderJson(
      resposta,
      200,
      mensagemDoProvedor(modelo, saida, roteirizada.stopReason ?? "end_turn"),
    );
  }

  const api = createServer((pedido, resposta) => {
    atenderApi(pedido, resposta).catch(() => {
      if (!resposta.headersSent) {
        responderJson(resposta, 500, erroDoProvedor(500, "falha no LLM falso"));
      }
    });
  });

  async function mudarModo(novo: Modo): Promise<void> {
    modo = novo;
    if (novo === "fora_do_ar") {
      await fechar(api);
    } else if (!api.listening) {
      await ouvir(api, opcoes.portaApi, opcoes.host);
    }
  }

  async function atenderControle(pedido: IncomingMessage, resposta: ServerResponse): Promise<void> {
    const metodo = pedido.method ?? "";
    const caminho = (pedido.url ?? "").split("?")[0] ?? "";
    const texto = await lerCorpo(pedido);
    const corpo: unknown = texto === "" ? {} : JSON.parse(texto);

    if (metodo === "GET" && caminho === "/saude") {
      responderJson(resposta, 200, { modo, chamadas: chamadas.length });
    } else if (metodo === "PUT" && caminho === "/roteiro" && ehObjeto(corpo)) {
      roteiro = {
        porConteudo: ehObjeto(corpo.porConteudo)
          ? (corpo.porConteudo as Record<string, Resposta>)
          : {},
        sequencia: Array.isArray(corpo.sequencia) ? [...(corpo.sequencia as Resposta[])] : [],
      };
      resposta.writeHead(204).end();
    } else if (metodo === "PUT" && caminho === "/modo" && ehObjeto(corpo)) {
      const novo = corpo.modo;
      if (
        novo !== "normal" &&
        novo !== "fora_do_ar" &&
        novo !== "lento" &&
        novo !== "resposta_invalida"
      ) {
        responderJson(resposta, 400, { codigo: "modo_invalido" });
        return;
      }
      atrasoMs = typeof corpo.atrasoMs === "number" ? corpo.atrasoMs : ATRASO_PADRAO_MS;
      await mudarModo(novo);
      responderJson(resposta, 200, { modo, atrasoMs });
    } else if (metodo === "GET" && caminho === "/chamadas") {
      responderJson(resposta, 200, chamadas);
    } else if (metodo === "DELETE" && caminho === "/chamadas") {
      chamadas = [];
      resposta.writeHead(204).end();
    } else if (metodo === "POST" && caminho === "/reiniciar") {
      roteiro = {};
      chamadas = [];
      atrasoMs = ATRASO_PADRAO_MS;
      await mudarModo("normal");
      resposta.writeHead(204).end();
    } else {
      responderJson(resposta, 404, { codigo: "nao_encontrado" });
    }
  }

  const controle = createServer((pedido, resposta) => {
    atenderControle(pedido, resposta).catch(() => {
      if (!resposta.headersSent) {
        responderJson(resposta, 400, { codigo: "requisicao_invalida" });
      }
    });
  });

  await ouvir(api, opcoes.portaApi, opcoes.host);
  await ouvir(controle, opcoes.portaControle, opcoes.host);

  return {
    async encerrar() {
      for (const espera of esperas) {
        clearTimeout(espera);
      }
      esperas.clear();
      await Promise.all([fechar(api), fechar(controle)]);
    },
  };
}
