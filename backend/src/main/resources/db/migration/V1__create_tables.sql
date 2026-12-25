create table users (
  id uuid primary key default gen_random_uuid(),
  email text not null,
  password_hash text not null,
  created_at timestamptz not null default now()
);
create unique index users_email on users (lower(email));

create table images (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references users on delete cascade,
  type text not null,
  data bytea not null,
  created_at timestamptz not null default now()
);
create index images_user on images (user_id);

create table leagues (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references users on delete cascade,
  name text not null,
  season text not null,
  format text not null,
  venue text not null default '',
  auction_date date,
  start_date date,
  organiser text not null default '',
  phone text not null default '',
  logo_id uuid references images on delete set null,
  total_players integer,                       -- null: as many as are registered
  purse integer not null default 100000,
  squad_size integer not null default 11,
  stage text not null default 'WHEEL' check (stage in ('WHEEL', 'PHOTO', 'CARD', 'SOLD')),
  picked uuid,
  version integer not null default 1,
  created_at timestamptz not null default now()
);
create index leagues_user on leagues (user_id);

create table players (
  id uuid primary key default gen_random_uuid(),
  seq bigint generated always as identity,
  league_id uuid not null references leagues on delete cascade,
  name text not null,
  role text not null,
  age integer not null,
  batting text not null,
  bowling text not null,
  base_price integer not null check (base_price > 0),
  photo_id uuid references images on delete set null
);
create index players_league on players (league_id, seq);

create table teams (
  id uuid primary key default gen_random_uuid(),
  seq bigint generated always as identity,
  league_id uuid not null references leagues on delete cascade,
  name text not null,
  color text not null
);
create index teams_league on teams (league_id, seq);

-- One row per player who has been through the auction. team_id is null when nobody bid.
create table results (
  seq bigint generated always as identity primary key,
  league_id uuid not null references leagues on delete cascade,
  player_id uuid not null unique references players on delete cascade,
  team_id uuid references teams on delete cascade,
  price integer not null default 0 check (price >= 0),
  created_at timestamptz not null default now()
);
create index results_league on results (league_id, seq);

-- Sign-ins, in the layout Spring Session expects.
create table spring_session (
  primary_id char(36) not null primary key,
  session_id char(36) not null,
  creation_time bigint not null,
  last_access_time bigint not null,
  max_inactive_interval int not null,
  expiry_time bigint not null,
  principal_name varchar(100)
);
create unique index spring_session_ix1 on spring_session (session_id);
create index spring_session_ix2 on spring_session (expiry_time);
create index spring_session_ix3 on spring_session (principal_name);

create table spring_session_attributes (
  session_primary_id char(36) not null references spring_session (primary_id) on delete cascade,
  attribute_name varchar(200) not null,
  attribute_bytes bytea not null,
  primary key (session_primary_id, attribute_name)
);
