-- De onde o jogador foi captado (ex.: "Appito"). Nulo = sem origem; vazio não é aceito (a aplicação grava nulo).
alter table jogador
    add column origem text,
    add constraint jogador_origem_valida check (length(trim(origem)) between 1 and 100);
