-- Caderneta: tabela de sincronização no Supabase.
-- Como usar: Supabase > SQL Editor > New query > colar tudo > Run. Pode rodar de novo sem problema.

create table if not exists public.sync_rows (
  user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
  tabela text not null,
  chave text not null,
  dados jsonb not null,
  hash text not null,
  origem text not null,
  atualizado_em timestamptz not null default now(),
  primary key (user_id, tabela, chave)
);

create index if not exists sync_rows_user_atualizado on public.sync_rows (user_id, atualizado_em);

-- A hora de atualização é sempre a do servidor (os aparelhos podem ter o relógio errado).
create or replace function public.sync_rows_marca_hora() returns trigger
language plpgsql as $$
begin
  new.atualizado_em := now();
  return new;
end $$;

drop trigger if exists sync_rows_hora on public.sync_rows;
create trigger sync_rows_hora before insert or update on public.sync_rows
  for each row execute function public.sync_rows_marca_hora();

-- Cada pessoa só enxerga e grava as próprias linhas. Não existe permissão de apagar.
alter table public.sync_rows enable row level security;

drop policy if exists "dono le" on public.sync_rows;
create policy "dono le" on public.sync_rows for select to authenticated using (auth.uid() = user_id);

drop policy if exists "dono insere" on public.sync_rows;
create policy "dono insere" on public.sync_rows for insert to authenticated with check (auth.uid() = user_id);

drop policy if exists "dono atualiza" on public.sync_rows;
create policy "dono atualiza" on public.sync_rows for update to authenticated
  using (auth.uid() = user_id) with check (auth.uid() = user_id);
