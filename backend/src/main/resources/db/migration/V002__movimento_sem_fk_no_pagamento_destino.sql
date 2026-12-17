-- pendencia_movimento é registro histórico da resolução "mover": o pagamento de destino pode ser
-- excluído depois (UC-09, RN-44), como já acontece com o de origem, que também não tem FK.
alter table pendencia_movimento
    drop constraint pendencia_movimento_pagamento_destino_id_fkey;
