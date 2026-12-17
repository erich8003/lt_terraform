create table notifications (
  id uuid primary key,
  user_id uuid not null,
  type varchar(30) not null,
  message varchar(500) not null,
  order_id uuid,
  created_at timestamp with time zone not null
);
create index idx_notifications_user on notifications (user_id);
create table processed_events (event_id varchar(64) primary key, processed_at timestamp with time zone not null);
