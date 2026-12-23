create table links (
    id bigint auto_increment primary key,
    code varchar(32) character set ascii collate ascii_bin not null unique,
    destination varchar(4096) not null
) engine=InnoDB default charset=utf8mb4;
