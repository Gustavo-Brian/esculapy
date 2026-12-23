create table clientes (
    data_nascimento date,
    data_cadastro datetime(6) not null,
    id bigint not null auto_increment,
    usuario_id bigint not null,
    cpf varchar(255) not null,
    nome varchar(255) not null,
    numero_celular varchar(255),
    primary key (id)
) engine=InnoDB;

create table contas_bancarias (
    id bigint not null auto_increment,
    agencia varchar(255) not null,
    codigo_banco varchar(255) not null,
    digito_verificador varchar(255) not null,
    documento_titular varchar(255) not null,
    nome_titular varchar(255) not null,
    numero_conta varchar(255) not null,
    tipo_conta varchar(255) not null,
    primary key (id)
) engine=InnoDB;

create table enderecos (
    cliente_id bigint,
    id bigint not null auto_increment,
    bairro varchar(255),
    cep varchar(255),
    cidade varchar(255),
    complemento varchar(255),
    estado varchar(255),
    logradouro varchar(255),
    numero varchar(255),
    tipo varchar(255),
    primary key (id)
) engine=InnoDB;

create table estoque_lojista (
    version bigint not null,
    ativo bit not null,
    preco decimal(19,2) not null,
    quantidade integer not null,
    farmacia_id bigint not null,
    id bigint not null auto_increment,
    produto_id bigint not null,
    primary key (id)
) engine=InnoDB;

create table farmaceuticos (
    data_cadastro datetime(6) not null,
    farmacia_id bigint not null,
    id bigint not null auto_increment,
    usuario_id bigint not null,
    cpf varchar(255) not null,
    crfp varchar(255) not null,
    nome varchar(255) not null,
    numero_celular varchar(255) not null,
    primary key (id)
) engine=InnoDB;

create table farmacias (
    conta_bancaria_id bigint,
    data_cadastro datetime(6) not null,
    endereco_comercial_id bigint,
    id bigint not null auto_increment,
    usuario_admin_id bigint not null,
    cnpj varchar(255) not null,
    crfj varchar(255) not null,
    email_contato varchar(255) not null,
    nome_fantasia varchar(255) not null,
    numero_celular_contato varchar(255) not null,
    razao_social varchar(255) not null,
    status enum ('ATIVO','PENDENTE_APROVACAO','SUSPENSO') not null,
    primary key (id)
) engine=InnoDB;

create table itens_pedido (
    preco_unitario decimal(19,2) not null,
    quantidade integer not null,
    estoque_lojista_id bigint not null,
    id bigint not null auto_increment,
    pedido_id bigint not null,
    primary key (id)
) engine=InnoDB;

create table pedidos (
    version bigint not null,
    valor_total decimal(19,2) not null,
    cliente_id bigint not null,
    data_pedido datetime(6),
    endereco_entrega_id bigint,
    id bigint not null auto_increment,
    status enum ('AGUARDANDO_CONFIRMACAO','AGUARDANDO_PAGAMENTO','AGUARDANDO_RECEITA','CANCELADO','CONFIRMADO','EM_PREPARACAO','EM_TRANSPORTE','ENTREGUE','PRONTO_PARA_ENTREGA','RECUSADO') not null,
    primary key (id)
) engine=InnoDB;

create table produtos_catalogo (
    ativo bit not null,
    id bigint not null auto_increment,
    descricao varchar(1000),
    bula_url varchar(255),
    codigo_registroms varchar(255) not null,
    ean varchar(255) not null,
    laboratorio varchar(255),
    nome varchar(255) not null,
    principio_ativo varchar(255),
    tipo_produto enum ('CONVENIENCIA','EQUIPAMENTO','MEDICAMENTO','PERFUMARIA','SUPLEMENTO') not null,
    tipo_receita enum ('AMARELA_A','AZUL_B','BRANCA_CONTROLE_ESPECIAL','BRANCA_SIMPLES','NAO_EXIGIDO') not null,
    primary key (id)
) engine=InnoDB;

create table receitas (
    version bigint not null,
    data_upload datetime(6),
    data_validacao datetime(6),
    farmaceutico_id bigint,
    id bigint not null auto_increment,
    pedido_id bigint not null,
    justificativa_rejeicao varchar(500),
    arquivo_url varchar(255) not null,
    status enum ('APROVADA','PENDENTE_VALIDACAO','REJEITADA') not null,
    primary key (id)
) engine=InnoDB;

create table roles (
    id bigint not null auto_increment,
    nome varchar(60),
    primary key (id)
) engine=InnoDB;

create table usuario_roles (
    role_id bigint not null,
    usuario_id bigint not null,
    primary key (role_id,
    usuario_id)
) engine=InnoDB;

create table usuarios (
    enabled bit not null,
    data_criacao datetime(6) not null,
    id bigint not null auto_increment,
    email varchar(255) not null,
    senha varchar(255) not null,
    primary key (id)
) engine=InnoDB;

alter table clientes add constraint uk_clientes_cpf unique (cpf);
alter table clientes add constraint uk_clientes_usuario_id unique (usuario_id);
alter table estoque_lojista add constraint uk_estoque_lojista_farmacia_id_produto_id unique (farmacia_id, produto_id);
alter table farmaceuticos add constraint uk_farmaceuticos_cpf unique (cpf);
alter table farmaceuticos add constraint uk_farmaceuticos_crfp unique (crfp);
alter table farmaceuticos add constraint uk_farmaceuticos_usuario_id unique (usuario_id);
alter table farmacias add constraint uk_farmacias_cnpj unique (cnpj);
alter table farmacias add constraint uk_farmacias_crfj unique (crfj);
alter table farmacias add constraint uk_farmacias_conta_bancaria_id unique (conta_bancaria_id);
alter table farmacias add constraint uk_farmacias_endereco_comercial_id unique (endereco_comercial_id);
alter table farmacias add constraint uk_farmacias_usuario_admin_id unique (usuario_admin_id);
alter table produtos_catalogo add constraint uk_produtos_catalogo_ean unique (ean);
alter table produtos_catalogo add constraint uk_produtos_catalogo_codigo_registroms unique (codigo_registroms);
alter table receitas add constraint uk_receitas_pedido_id unique (pedido_id);
alter table roles add constraint uk_roles_nome unique (nome);
alter table usuarios add constraint uk_usuarios_email unique (email);
alter table clientes add constraint fk_clientes_usuario_id foreign key (usuario_id) references usuarios (id);
alter table enderecos add constraint fk_enderecos_cliente_id foreign key (cliente_id) references clientes (id);
alter table estoque_lojista add constraint fk_estoque_lojista_farmacia_id foreign key (farmacia_id) references farmacias (id);
alter table estoque_lojista add constraint fk_estoque_lojista_produto_id foreign key (produto_id) references produtos_catalogo (id);
alter table farmaceuticos add constraint fk_farmaceuticos_farmacia_id foreign key (farmacia_id) references farmacias (id);
alter table farmaceuticos add constraint fk_farmaceuticos_usuario_id foreign key (usuario_id) references usuarios (id);
alter table farmacias add constraint fk_farmacias_conta_bancaria_id foreign key (conta_bancaria_id) references contas_bancarias (id);
alter table farmacias add constraint fk_farmacias_endereco_comercial_id foreign key (endereco_comercial_id) references enderecos (id);
alter table farmacias add constraint fk_farmacias_usuario_admin_id foreign key (usuario_admin_id) references usuarios (id);
alter table itens_pedido add constraint fk_itens_pedido_estoque_lojista_id foreign key (estoque_lojista_id) references estoque_lojista (id);
alter table itens_pedido add constraint fk_itens_pedido_pedido_id foreign key (pedido_id) references pedidos (id);
alter table pedidos add constraint fk_pedidos_cliente_id foreign key (cliente_id) references clientes (id);
alter table pedidos add constraint fk_pedidos_endereco_entrega_id foreign key (endereco_entrega_id) references enderecos (id);
alter table receitas add constraint fk_receitas_farmaceutico_id foreign key (farmaceutico_id) references farmaceuticos (id);
alter table receitas add constraint fk_receitas_pedido_id foreign key (pedido_id) references pedidos (id);
alter table usuario_roles add constraint fk_usuario_roles_role_id foreign key (role_id) references roles (id);
alter table usuario_roles add constraint fk_usuario_roles_usuario_id foreign key (usuario_id) references usuarios (id);

alter table estoque_lojista add constraint ck_offer check (quantidade >= 0 and preco > 0);
alter table itens_pedido add constraint ck_line check (quantidade > 0 and preco_unitario > 0);
alter table itens_pedido add constraint uk_order_offer unique (pedido_id, estoque_lojista_id);
alter table pedidos add constraint ck_total check (valor_total > 0);

insert into roles (nome) values
    ('ROLE_ADMIN'), ('ROLE_LOJISTA_ADMIN'), ('ROLE_CLIENTE'), ('ROLE_FARMACEUTICO');
