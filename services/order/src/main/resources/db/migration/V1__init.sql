create table orders (
  id uuid primary key,
  user_id uuid not null,
  status varchar(20) not null,
  total numeric(14,2) not null,
  created_at timestamp with time zone not null,
  updated_at timestamp with time zone not null
);
create index idx_orders_user on orders (user_id);
create table order_items (
  id uuid primary key,
  order_id uuid not null references orders (id),
  product_id uuid not null,
  name_snapshot varchar(255) not null,
  unit_price numeric(14,2) not null,
  quantity integer not null
);
create table processed_events (event_id varchar(64) primary key, processed_at timestamp with time zone not null);
