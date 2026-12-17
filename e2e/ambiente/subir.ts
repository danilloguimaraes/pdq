// Sobe o ambiente de aceitação (ADR-10): Postgres de teste, LLM falso (C-16) e pdq-aceitacao.jar (C-15).
// Usado pelo webServer do Playwright. Precisa de JAVA_HOME com o JDK 21 (rodar por bin/java21).
import { type ChildProcess, execFileSync, spawn } from "node:child_process";
import { existsSync } from "node:fs";
import { resolve } from "node:path";
import { iniciarLlmFalso } from "../llm-falso/servidor.ts";
import {
  APLICACAO,
  ARQUIVO_COMPOSE,
  BANCO,
  LLM_FALSO,
  PROJETO_COMPOSE,
  URL_LLM_FALSO,
} from "./config.ts";

function compose(...argumentos: string[]): void {
  execFileSync("docker", ["compose", "-f", ARQUIVO_COMPOSE, "-p", PROJETO_COMPOSE, ...argumentos], {
    stdio: "inherit",
    env: { ...process.env, PDQ_E2E_BANCO_PORTA: String(BANCO.porta) },
  });
}

const javaHome = process.env.JAVA_HOME;
if (javaHome === undefined || javaHome === "") {
  console.error("JAVA_HOME não definido. Rode a aceitação por bin/java21.");
  process.exit(1);
}
const java = resolve(javaHome, "bin", "java");
if (!existsSync(APLICACAO.jar)) {
  console.error(
    `${APLICACAO.jar} não encontrado. Rode: bin/java21 ./mvnw -B -q package -DskipTests`,
  );
  process.exit(1);
}

compose("up", "-d", "--wait");

const llmFalso = await iniciarLlmFalso({
  host: LLM_FALSO.host,
  portaApi: LLM_FALSO.portaApi,
  portaControle: LLM_FALSO.portaControle,
});

const aplicacao: ChildProcess = spawn(java, ["-jar", APLICACAO.jar], {
  stdio: "inherit",
  env: {
    ...process.env,
    PDQ_BANCO_URL: `jdbc:postgresql://${BANCO.host}:${String(BANCO.porta)}/${BANCO.nome}`,
    PDQ_BANCO_USUARIO: BANCO.usuario,
    PDQ_BANCO_SENHA: BANCO.senha,
    PDQ_LLM_URL_BASE: URL_LLM_FALSO,
    PDQ_LLM_CHAVE: "chave-do-llm-falso",
    PDQ_LLM_LIMITE_LISTA: "5s",
    PDQ_LLM_LIMITE_EXTRATO: "10s",
    PDQ_FUSO: "America/Sao_Paulo",
    SERVER_PORT: String(APLICACAO.porta),
    PDQ_ACESSO_HOSTSPERMITIDOS: `localhost:${String(APLICACAO.porta)},127.0.0.1:${String(APLICACAO.porta)}`,
  },
});

let encerrando = false;

async function encerrar(codigo: number): Promise<void> {
  if (encerrando) {
    return;
  }
  encerrando = true;
  if (aplicacao.exitCode === null && aplicacao.signalCode === null) {
    const fim = new Promise<void>((pronto) =>
      aplicacao.once("exit", () => {
        pronto();
      }),
    );
    aplicacao.kill("SIGTERM");
    await fim;
  }
  await llmFalso.encerrar();
  try {
    compose("down");
  } catch {
    // O contêiner usa tmpfs; se não descer agora, desce na próxima execução.
  }
  process.exit(codigo);
}

aplicacao.on("exit", (codigo) => {
  if (!encerrando) {
    console.error(`A aplicação de aceitação parou (saída ${String(codigo)}).`);
    void encerrar(1);
  }
});
process.on("SIGTERM", () => void encerrar(0));
process.on("SIGINT", () => void encerrar(0));
