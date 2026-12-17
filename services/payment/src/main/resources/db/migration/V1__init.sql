create table payments (
  id uuid primary key,
  order_id uuid not null unique,
  user_id uuid not null,
  amount numeric(14,2) not null,
  status varchar(10) not null,
  created_at timestamp with time zone not null
);
create table processed_events (event_id varchar(64) primary key, processed_at timestamp with time zone not null);
