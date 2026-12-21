-- Login com Google e autorização por papéis (RBAC): o usuário passa a ser identificado pelo e-mail da conta Google
-- e a senha local deixa de existir.
update usuario set login = lower(login);

alter table usuario drop column hash_senha;
alter table usuario rename column login to email;
alter table usuario rename constraint usuario_login_unico to usuario_email_unico;
alter table usuario add column nome text;
alter table usuario add column google_sub text;
alter table usuario add constraint usuario_email_minusculo check (email = lower(email));
create unique index usuario_google_sub_unico on usuario (google_sub) where google_sub is not null;

-- Um usuário pode ter vários papéis.
create table usuario_papel (
    usuario_id    bigint      not null references usuario (id) on delete cascade,
    papel         text        not null,
    atribuido_em  timestamptz not null default now(),
    primary key (usuario_id, papel),
    constraint usuario_papel_valido check (papel in ('administrador', 'organizador', 'atleta', 'administrador_de_locais'))
);

-- Organizador vale para os jogos atribuídos a ele; administrador de locais, para os locais atribuídos a ele.
create table jogo_organizador (
    usuario_id  bigint not null references usuario (id) on delete cascade,
    jogo_id     bigint not null references jogo (id) on delete cascade,
    primary key (usuario_id, jogo_id)
);
create index jogo_organizador_jogo_idx on jogo_organizador (jogo_id);

create table local_administrador (
    usuario_id  bigint not null references usuario (id) on delete cascade,
    local_id    bigint not null references local (id) on delete cascade,
    primary key (usuario_id, local_id)
);
create index local_administrador_local_idx on local_administrador (local_id);

-- O administrador ativa e desativa jogos e locais.
alter table jogo add column ativo boolean not null default true;
alter table local add column ativo boolean not null default true;

-- Quem já usava o sistema continua com o acesso que tinha: administrador e organizador de todos os jogos.
insert into usuario_papel (usuario_id, papel) select id, 'administrador' from usuario;
insert into usuario_papel (usuario_id, papel) select id, 'organizador' from usuario;
insert into jogo_organizador (usuario_id, jogo_id) select u.id, j.id from usuario u cross join jogo j;
