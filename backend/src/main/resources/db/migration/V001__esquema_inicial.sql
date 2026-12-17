-- Esquema inicial do pdq (07, Modelo de dados; ADR-03, ADR-11).
-- Chaves bigint identity, textos text, datas date, momentos timestamptz, dinheiro bigint em centavos.
-- Colunas *_chave guardam a chave de nome calculada no domínio (ADR-06).

-- Usuário (RNF-01, RN-03)
create table usuario (
    id          bigint generated always as identity primary key,
    login       text        not null,
    hash_senha  text        not null,
    ativo       boolean     not null default true,
    criado_em   timestamptz not null default now(),
    constraint usuario_login_unico unique (login)
);

-- Jogador (agregado), com contatos na forma normalizada (INV-44, RNF-17)
create table jogador (
    id                 bigint generated always as identity primary key,
    nome               text        not null,
    nome_chave         text        not null,
    tipo               text        not null,
    posicao_padrao     text,
    convidante_id      bigint      references jogador (id),
    ativo              boolean     not null default true,
    contato_telefone   text,
    contato_email      text,
    contato_whatsapp   text,
    contato_instagram  text,
    contato_linkedin   text,
    contato_facebook   text,
    criado_em          timestamptz not null default now(),
    constraint jogador_nome_preenchido check (length(trim(nome)) > 0),
    constraint jogador_tipo_valido check (tipo in ('mensalista', 'avulso')),
    constraint jogador_posicao_valida check (posicao_padrao in ('goleiro', 'linha')),
    constraint jogador_convidante_proprio check (convidante_id <> id),
    constraint jogador_contato_telefone check (contato_telefone ~ '^[0-9]{10,11}$'),
    constraint jogador_contato_whatsapp check (contato_whatsapp ~ '^[0-9]{10,11}$'),
    constraint jogador_contato_instagram check (contato_instagram ~ '^[A-Za-z0-9._]{1,30}$'),
    constraint jogador_contato_linkedin check (contato_linkedin ~ '^[A-Za-z0-9-]{1,100}$'),
    constraint jogador_contato_facebook check (contato_facebook ~ '^[A-Za-z0-9.]{1,100}$'),
    constraint jogador_contato_email check (length(contato_email) <= 254 and contato_email !~ '\s')
);
create index jogador_nome_chave_idx on jogador (nome_chave);

create table jogador_apelido (
    id           bigint generated always as identity primary key,
    jogador_id   bigint      not null references jogador (id) on delete cascade,
    texto        text        not null,
    texto_chave  text        not null,
    origem       text        not null,
    criado_em    timestamptz not null default now(),
    constraint jogador_apelido_origem_valida check (origem in ('lista', 'extrato', 'migracao', 'cadastro')),
    constraint jogador_apelido_unico unique (jogador_id, texto_chave)
);
create index jogador_apelido_texto_chave_idx on jogador_apelido (texto_chave);

-- Foto do jogador: só versões derivadas, sem metadados (ADR-11, INV-43)
create table jogador_foto (
    id              bigint generated always as identity primary key,
    jogador_id      bigint      not null references jogador (id) on delete cascade,
    exibicao        bytea       not null,
    exibicao_mime   text        not null,
    miniatura       bytea       not null,
    miniatura_mime  text        not null,
    largura         integer     not null,
    altura          integer     not null,
    criada_em       timestamptz not null default now(),
    constraint jogador_foto_uma_por_jogador unique (jogador_id),
    constraint jogador_foto_exibicao_mime check (exibicao_mime in ('image/jpeg', 'image/png')),
    constraint jogador_foto_miniatura_mime check (miniatura_mime in ('image/jpeg', 'image/png'))
);

-- Benefício: no máximo um por jogador, sem histórico (INV-51, RN-82)
create table jogador_beneficio (
    jogador_id     bigint      primary key references jogador (id) on delete cascade,
    percentual     integer     not null,
    contribuicao   text        not null,
    desde          date        not null,
    atualizado_em  timestamptz not null default now(),
    constraint jogador_beneficio_percentual check (percentual between 1 and 100),
    constraint jogador_beneficio_contribuicao check (length(trim(contribuicao)) between 1 and 200)
);

-- Local (agregado), com perfil e contatos (INV-07, INV-45)
create table local (
    id                 bigint generated always as identity primary key,
    nome               text not null,
    nome_chave         text not null,
    endereco           text,
    observacoes        text,
    contato_telefone   text,
    contato_whatsapp   text,
    contato_email      text,
    contato_site       text,
    contato_instagram  text,
    constraint local_nome_unico unique (nome_chave),
    constraint local_endereco_tamanho check (length(endereco) <= 500),
    constraint local_observacoes_tamanho check (length(observacoes) <= 2000),
    constraint local_contato_telefone check (contato_telefone ~ '^[0-9]{10,11}$'),
    constraint local_contato_whatsapp check (contato_whatsapp ~ '^[0-9]{10,11}$'),
    constraint local_contato_instagram check (contato_instagram ~ '^[A-Za-z0-9._]{1,30}$'),
    constraint local_contato_email check (length(contato_email) <= 254 and contato_email !~ '\s'),
    constraint local_contato_site check (length(contato_site) <= 254 and contato_site !~ '\s')
);

create table local_foto (
    id              bigint generated always as identity primary key,
    local_id        bigint      not null references local (id) on delete cascade,
    legenda         text,
    exibicao        bytea       not null,
    exibicao_mime   text        not null,
    miniatura       bytea       not null,
    miniatura_mime  text        not null,
    largura         integer     not null,
    altura          integer     not null,
    criada_em       timestamptz not null default now(),
    constraint local_foto_legenda check (legenda is null or length(trim(legenda)) between 1 and 200),
    constraint local_foto_exibicao_mime check (exibicao_mime in ('image/jpeg', 'image/png')),
    constraint local_foto_miniatura_mime check (miniatura_mime in ('image/jpeg', 'image/png'))
);
create index local_foto_local_idx on local_foto (local_id, id);

-- Jogo (agregado). Sem unicidade de data (RN-13). Partida avulsa é calculada (INV-48).
create table jogo (
    id                  bigint generated always as identity primary key,
    data                date        not null,
    local_id            bigint      not null references local (id),
    origem              text        not null,
    situacao            text        not null,
    conta_nas_partidas  boolean,
    criado_em           timestamptz not null default now(),
    constraint jogo_origem_valida check (origem in ('sistema', 'migracao')),
    constraint jogo_situacao_valida check (situacao in ('aberto', 'conferido')),
    constraint jogo_migrado_conferido check (origem = 'sistema' or situacao = 'conferido'),
    constraint jogo_marcacao_so_sistema check ((origem = 'sistema') = (conta_nas_partidas is not null))
);
create index jogo_data_idx on jogo (data);

create table versao_lista (
    id              bigint generated always as identity primary key,
    jogo_id         bigint      not null references jogo (id),
    texto           text        not null,
    confirmada_em   timestamptz not null,
    substituida_em  timestamptz
);
create unique index versao_lista_atual_unica on versao_lista (jogo_id) where substituida_em is null;

create table presenca (
    id                 bigint generated always as identity primary key,
    jogo_id            bigint  not null references jogo (id),
    jogador_id         bigint  not null references jogador (id),
    secao              text,
    numero             integer,
    nome_como_escrito  text,
    situacao           text    not null,
    anotacao           text,
    constraint presenca_unica unique (jogo_id, jogador_id),
    constraint presenca_secao_valida check (secao in ('goleiro_fixo', 'linha', 'reserva')),
    constraint presenca_situacao_valida check (situacao in ('presente', 'falta', 'reserva')),
    constraint presenca_secao_situacao check (secao is null or ((secao = 'reserva') = (situacao = 'reserva'))),
    constraint presenca_numero_positivo check (numero is null or numero > 0),
    constraint presenca_migrada check (
        secao is not null
        or (numero is null and nome_como_escrito is null and anotacao is null and situacao in ('presente', 'falta'))
    )
);
create index presenca_jogador_idx on presenca (jogador_id);

-- Configuração: tipos de valor (INV-22, INV-23)
create table configuracao_valor (
    id              bigint generated always as identity primary key,
    tipo            text        not null,
    valor_centavos  bigint      not null,
    dia_vencimento  integer,
    vigente_desde   date        not null,
    criado_em       timestamptz not null default now(),
    constraint configuracao_valor_tipo_valido check (tipo in ('mensalidade', 'avulso')),
    constraint configuracao_valor_positivo check (valor_centavos > 0),
    constraint configuracao_valor_dia_por_tipo check ((tipo = 'mensalidade') = (dia_vencimento is not null)),
    constraint configuracao_valor_dia_valido check (dia_vencimento between 1 and 31),
    constraint configuracao_valor_vigencia_unica unique (tipo, vigente_desde)
);

-- Configuração: dias de jogo. Bit 0 = segunda ... bit 6 = domingo (INV-22, INV-23, INV-24)
create table configuracao_dias_jogo (
    id             bigint generated always as identity primary key,
    vigente_desde  date        not null,
    dias_semana    smallint    not null,
    criado_em      timestamptz not null default now(),
    constraint configuracao_dias_jogo_vigencia_unica unique (vigente_desde),
    constraint configuracao_dias_jogo_dias check (dias_semana between 1 and 127)
);

-- Extratos (ADR-05, RNF-15)
create table extrato_arquivo (
    sha256         text        primary key,
    conteudo       bytea       not null,
    tipo_mime      text        not null,
    tamanho_bytes  bigint      not null,
    recebido_em    timestamptz not null default now()
);

create table extrato (
    id              bigint generated always as identity primary key,
    arquivo_sha256  text        not null references extrato_arquivo (sha256),
    nome_arquivo    text        not null,
    enviado_em      timestamptz not null,
    periodo_de      date,
    periodo_ate     date
);

create table leitura_extrato (
    id              bigint generated always as identity primary key,
    arquivo_sha256  text        not null references extrato_arquivo (sha256),
    versao_leitura  text        not null,
    situacao        text        not null,
    resultado       jsonb,
    erro_codigo     text,
    iniciada_em     timestamptz not null,
    concluida_em    timestamptz,
    constraint leitura_extrato_situacao_valida check (situacao in ('lendo', 'concluida', 'falhou'))
);
create unique index leitura_extrato_concluida_unica
    on leitura_extrato (arquivo_sha256, versao_leitura) where situacao = 'concluida';

create table extrato_entrada (
    id                        bigint generated always as identity primary key,
    extrato_id                bigint      not null references extrato (id),
    indice_leitura            integer     not null,
    lida_data                 date        not null,
    lida_pagador              text,
    lida_valor_centavos       bigint      not null,
    lida_descricao            text,
    corrigida_data            date,
    corrigida_pagador         text,
    corrigida_valor_centavos  bigint,
    identidade_chave          text        not null,
    ocorrencia                integer     not null,
    situacao                  text        not null,
    jogador_pagador_id        bigint      references jogador (id),
    motivo_ignorada           text,
    gravada_em                timestamptz not null,
    constraint extrato_entrada_identidade_unica unique (identidade_chave, ocorrencia),
    constraint extrato_entrada_valor_positivo check (lida_valor_centavos > 0),
    constraint extrato_entrada_situacao_valida check (situacao in ('pendente', 'conciliada', 'ignorada'))
);
create index extrato_entrada_extrato_situacao_idx on extrato_entrada (extrato_id, situacao);

-- Cobrança (agregado), com benefício e isenção (INV-06, INV-19, INV-20, INV-52, INV-53)
create table cobranca (
    id                      bigint generated always as identity primary key,
    jogador_id              bigint      not null references jogador (id),
    tipo                    text        not null,
    mes_referencia          date,
    jogo_id                 bigint      references jogo (id),
    valor_cheio_centavos    bigint      not null,
    beneficio_percentual    integer,
    beneficio_contribuicao  text,
    valor_centavos          bigint      not null,
    isenta                  boolean     generated always as (coalesce(beneficio_percentual = 100, false)) stored,
    vencimento              date        not null,
    configuracao_id         bigint      not null references configuracao_valor (id),
    situacao                text        not null,
    gerada_em               timestamptz not null,
    dispensa_motivo         text,
    dispensada_em           date,
    dispensa_origem         text,
    constraint cobranca_tipo_valido check (tipo in ('mensalidade', 'avulso')),
    constraint cobranca_situacao_valida check (situacao in ('aberta', 'paga', 'dispensada')),
    constraint cobranca_dispensa_origem_valida check (dispensa_origem in ('tela', 'recolagem', 'pendencia')),
    constraint cobranca_referencia_por_tipo check (
        (tipo = 'mensalidade' and mes_referencia is not null and jogo_id is null
            and date_trunc('month', mes_referencia)::date = mes_referencia)
        or (tipo = 'avulso' and jogo_id is not null and mes_referencia is null)
    ),
    constraint cobranca_valor_cheio_positivo check (valor_cheio_centavos > 0),
    constraint cobranca_beneficio_par check ((beneficio_percentual is null) = (beneficio_contribuicao is null)),
    constraint cobranca_beneficio_percentual check (beneficio_percentual between 1 and 100),
    constraint cobranca_valor_com_beneficio check (
        valor_centavos = valor_cheio_centavos - coalesce((valor_cheio_centavos * beneficio_percentual + 50) / 100, 0)
    ),
    constraint cobranca_valor_positivo_ou_isenta check (valor_centavos > 0 or isenta),
    constraint cobranca_isenta_quitada check (not isenta or situacao in ('paga', 'dispensada')),
    constraint cobranca_dispensa_completa check (
        (situacao = 'dispensada') = (dispensa_motivo is not null and dispensada_em is not null and dispensa_origem is not null)
    )
);
create unique index cobranca_mensalidade_unica on cobranca (jogador_id, mes_referencia) where tipo = 'mensalidade';
create unique index cobranca_avulso_unica on cobranca (jogador_id, jogo_id) where tipo = 'avulso' and situacao <> 'dispensada';
create index cobranca_aberta_idx on cobranca (jogador_id, vencimento) where situacao = 'aberta';

create table pagamento (
    id                      bigint generated always as identity primary key,
    cobranca_id             bigint      not null references cobranca (id),
    data                    date        not null,
    valor_centavos          bigint      not null,
    forma                   text        not null,
    extrato_entrada_id      bigint      references extrato_entrada (id),
    observacao              text,
    movido_de_pagamento_id  bigint,
    criado_em               timestamptz not null default now(),
    constraint pagamento_valor_positivo check (valor_centavos > 0),
    constraint pagamento_forma_valida check (forma in ('dinheiro', 'extrato')),
    constraint pagamento_forma_entrada check ((forma = 'extrato') = (extrato_entrada_id is not null))
);
create index pagamento_cobranca_idx on pagamento (cobranca_id);
create index pagamento_extrato_entrada_idx on pagamento (extrato_entrada_id);

-- Pendência (agregado). Nenhuma ligação com o estado da cobrança (RN-73, INV-37)
create table pendencia (
    id                bigint generated always as identity primary key,
    jogo_id           bigint      not null references jogo (id),
    jogador_id        bigint      not null references jogador (id),
    cobranca_id       bigint      not null references cobranca (id),
    motivo            text        not null,
    criada_em         timestamptz not null,
    situacao          text        not null,
    resolucao         text,
    resolucao_motivo  text,
    resolvida_em      timestamptz,
    constraint pendencia_situacao_valida check (situacao in ('aberta', 'resolvida')),
    constraint pendencia_resolucao_valida check (resolucao in ('manter', 'dispensar', 'mover')),
    constraint pendencia_resolvida_completa check ((situacao = 'resolvida') = (resolucao is not null and resolvida_em is not null)),
    constraint pendencia_dispensar_com_motivo check (resolucao is distinct from 'dispensar' or resolucao_motivo is not null)
);
create unique index pendencia_aberta_unica on pendencia (cobranca_id) where situacao = 'aberta';

create table pendencia_movimento (
    id                           bigint generated always as identity primary key,
    pendencia_id                 bigint not null references pendencia (id),
    pagamento_origem_id          bigint not null,
    valor_origem_antes_centavos  bigint not null,
    pagamento_destino_id         bigint not null references pagamento (id),
    cobranca_destino_id          bigint not null references cobranca (id),
    valor_centavos               bigint not null,
    constraint pendencia_movimento_valor_positivo check (valor_centavos > 0)
);
