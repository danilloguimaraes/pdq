// Sobe só o LLM falso, para uso manual em desenvolvimento: npm run llm-falso -w e2e
import { LLM_FALSO } from "../ambiente/config.ts";
import { iniciarLlmFalso } from "./servidor.ts";

const llmFalso = await iniciarLlmFalso({
  host: LLM_FALSO.host,
  portaApi: LLM_FALSO.portaApi,
  portaControle: LLM_FALSO.portaControle,
});
console.log(
  `LLM falso: API em ${String(LLM_FALSO.portaApi)}, controle em ${String(LLM_FALSO.portaControle)}.`,
);

async function encerrar(): Promise<void> {
  await llmFalso.encerrar();
  process.exit(0);
}
process.on("SIGTERM", () => void encerrar());
process.on("SIGINT", () => void encerrar());
