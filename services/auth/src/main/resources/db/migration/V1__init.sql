create table credentials (
  user_id uuid primary key,
  email varchar(255) not null unique,
  password_hash varchar(100) not null,
  role varchar(10) not null,
  created_at timestamp with time zone not null
);
create table processed_events (event_id varchar(64) primary key, processed_at timestamp with time zone not null);
