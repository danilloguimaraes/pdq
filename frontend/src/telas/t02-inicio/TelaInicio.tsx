// T-02 Início (UC-01 passo 4; protótipo t02-inicio.html). Os blocos de jogos abertos, cobranças, pendências e
// extratos entram com as fatias dos seus casos de uso (UC-04, UC-11, UC-13, UC-10).
import { useSessao } from "../../app/sessao.ts";
import { dataComDiaDaSemana } from "../../util/datas.ts";

export function TelaInicio() {
  const { data: sessao } = useSessao();
  return (
    <div className="cabecalho">
      <div>
        <h1>Início</h1>
        {sessao !== undefined && <p className="sub">{dataComDiaDaSemana(sessao.hoje)}</p>}
      </div>
    </div>
  );
}
