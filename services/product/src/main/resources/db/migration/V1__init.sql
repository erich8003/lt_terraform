create table products (
  id uuid primary key,
  name varchar(255) not null,
  description varchar(2000),
  price numeric(14,2) not null check (price >= 0),
  stock integer not null check (stock >= 0),
  created_at timestamp with time zone not null
);
create table processed_events (event_id varchar(64) primary key, processed_at timestamp with time zone not null);
