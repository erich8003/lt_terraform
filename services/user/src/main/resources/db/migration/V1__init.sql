create table profiles (
  user_id uuid primary key,
  email varchar(255) not null,
  full_name varchar(255) not null,
  phone varchar(40),
  created_at timestamp with time zone not null,
  updated_at timestamp with time zone not null
);
create table processed_events (event_id varchar(64) primary key, processed_at timestamp with time zone not null);
