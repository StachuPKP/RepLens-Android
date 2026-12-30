-- =============================================================================
-- RepLens Android — Initial Supabase Schema, RLS, Storage & Global Seed
-- Migration: 001_initial_schema.sql
-- Compatible with PostgreSQL 15–17+ and Supabase Data API (post-Oct 2026 grants)
-- Safe & idempotent: can be applied via Supabase CLI/MCP or pasted in SQL Editor.
-- =============================================================================

create extension if not exists "pgcrypto";

-- -----------------------------------------------------------------------------
-- 1. Enums
-- -----------------------------------------------------------------------------
do $$ begin
  create type public.load_unit as enum ('kg', 'plates', 'bw_plus');
exception when duplicate_object then null; end $$;

do $$ begin
  create type public.meal_source as enum ('ai_photo', 'ai_suggestion', 'barcode', 'favorite', 'manual');
exception when duplicate_object then null; end $$;

do $$ begin
  create type public.gender as enum ('male', 'female', 'other');
exception when duplicate_object then null; end $$;

-- -----------------------------------------------------------------------------
-- 2. Trigger Helpers
-- -----------------------------------------------------------------------------
create or replace function public.set_updated_at()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
  new.updated_at = now();
  return new;
end;
$$;

-- -----------------------------------------------------------------------------
-- 3. Tables
-- -----------------------------------------------------------------------------

-- 3.1 user_profile
create table if not exists public.user_profile (
  user_id              uuid primary key references auth.users (id) on delete cascade,
  display_name         text,
  height_cm            numeric(5,1) check (height_cm is null or height_cm between 80 and 260),
  sex                  text not null default 'male' check (sex in ('male', 'female')),
  birth_year           integer check (birth_year is null or birth_year between 1900 and 2100),
  birth_date           date,
  gender               public.gender,
  kcal_target          integer check (kcal_target is null or kcal_target between 0 and 10000),
  protein_target       integer check (protein_target is null or protein_target >= 0),
  carbs_target         integer check (carbs_target is null or carbs_target >= 0),
  fat_target           integer check (fat_target is null or fat_target >= 0),
  weekly_workout_goal  smallint not null default 3 check (weekly_workout_goal between 0 and 14),
  dietary_preferences  jsonb not null default '{"disliked_foods": [], "allergies": [], "kitchen_equipment": [], "diet_notes": ""}'::jsonb,
  created_at           timestamptz not null default now(),
  updated_at           timestamptz not null default now()
);

drop trigger if exists trg_user_profile_updated_at on public.user_profile;
create trigger trg_user_profile_updated_at
  before update on public.user_profile
  for each row execute function public.set_updated_at();

-- Automatically provision empty profile row on Auth sign-up
create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  insert into public.user_profile (user_id)
  values (new.id)
  on conflict (user_id) do nothing;
  return new;
end;
$$;

revoke execute on function public.handle_new_user() from public, anon, authenticated;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function public.handle_new_user();

-- 3.2 exercises (global library rows have user_id = null, custom rows belong to user_id)
create table if not exists public.exercises (
  id                 uuid primary key default gen_random_uuid(),
  user_id            uuid references auth.users (id) on delete cascade,
  name               text not null check (char_length(name) between 1 and 120),
  load_unit          public.load_unit not null default 'kg',
  primary_muscles    text[] not null default '{}',
  secondary_muscles  text[] not null default '{}',
  equipment_note     text,
  is_custom          boolean not null default false,
  created_at         timestamptz not null default now(),
  updated_at         timestamptz not null default now(),
  constraint exercises_custom_owner check (
    (is_custom = false and user_id is null) or (is_custom = true and user_id is not null)
  )
);

create unique index if not exists exercises_global_name_uq
  on public.exercises (lower(name)) where user_id is null;
create unique index if not exists exercises_user_name_uq
  on public.exercises (user_id, lower(name)) where user_id is not null;
create index if not exists exercises_primary_muscles_gin
  on public.exercises using gin (primary_muscles);

drop trigger if exists trg_exercises_updated_at on public.exercises;
create trigger trg_exercises_updated_at
  before update on public.exercises
  for each row execute function public.set_updated_at();

-- 3.3 workout_templates
create table if not exists public.workout_templates (
  id          uuid primary key default gen_random_uuid(),
  user_id     uuid not null default auth.uid() references auth.users (id) on delete cascade,
  name        text not null check (char_length(name) between 1 and 80),
  notes       text,
  sort_order  integer not null default 0,
  created_at  timestamptz not null default now(),
  updated_at  timestamptz not null default now()
);

create index if not exists workout_templates_user_idx
  on public.workout_templates (user_id, sort_order);

drop trigger if exists trg_workout_templates_updated_at on public.workout_templates;
create trigger trg_workout_templates_updated_at
  before update on public.workout_templates
  for each row execute function public.set_updated_at();

-- 3.4 template_exercises
create table if not exists public.template_exercises (
  id               uuid primary key default gen_random_uuid(),
  user_id          uuid not null default auth.uid() references auth.users (id) on delete cascade,
  template_id      uuid not null references public.workout_templates (id) on delete cascade,
  exercise_id      uuid not null references public.exercises (id) on delete cascade,
  position         integer not null default 0,
  target_sets      smallint not null default 3 check (target_sets between 1 and 20),
  target_reps_min  smallint check (target_reps_min is null or target_reps_min between 1 and 100),
  target_reps_max  smallint check (target_reps_max is null or target_reps_max between 1 and 100),
  rest_seconds     smallint check (rest_seconds is null or rest_seconds between 0 and 900),
  notes            text,
  created_at       timestamptz not null default now(),
  constraint template_exercises_reps_range check (
    target_reps_min is null or target_reps_max is null or target_reps_min <= target_reps_max
  )
);

create index if not exists template_exercises_template_idx
  on public.template_exercises (template_id, position);
create index if not exists template_exercises_user_idx
  on public.template_exercises (user_id);
create index if not exists template_exercises_exercise_idx
  on public.template_exercises (exercise_id);

-- 3.5 workouts
create table if not exists public.workouts (
  id           uuid primary key default gen_random_uuid(),
  user_id      uuid not null default auth.uid() references auth.users (id) on delete cascade,
  template_id  uuid references public.workout_templates (id) on delete set null,
  name         text not null default 'Trening',
  started_at   timestamptz not null default now(),
  finished_at  timestamptz,
  notes        text,
  created_at   timestamptz not null default now(),
  constraint workouts_time_order check (finished_at is null or finished_at >= started_at)
);

create index if not exists workouts_user_started_idx
  on public.workouts (user_id, started_at desc);
create index if not exists workouts_user_finished_idx
  on public.workouts (user_id, finished_at desc);
create index if not exists workouts_template_idx
  on public.workouts (template_id);

-- 3.6 workout_sets
create table if not exists public.workout_sets (
  id              uuid primary key default gen_random_uuid(),
  user_id         uuid not null default auth.uid() references auth.users (id) on delete cascade,
  workout_id      uuid not null references public.workouts (id) on delete cascade,
  exercise_id     uuid not null references public.exercises (id) on delete restrict,
  exercise_order  integer not null default 0,
  set_order       integer not null default 1,
  load_value      numeric(6,2) check (load_value is null or load_value >= 0),
  reps            integer check (reps is null or reps between 0 and 1000),
  rir             integer check (rir is null or rir between 0 and 10),
  is_warmup       boolean not null default false,
  is_completed    boolean not null default false,
  created_at      timestamptz not null default now()
);

create index if not exists workout_sets_workout_idx
  on public.workout_sets (workout_id, exercise_order, set_order);
create index if not exists workout_sets_user_exercise_idx
  on public.workout_sets (user_id, exercise_id);
create index if not exists workout_sets_exercise_idx
  on public.workout_sets (exercise_id);

-- 3.7 body_metrics
create table if not exists public.body_metrics (
  id             uuid primary key default gen_random_uuid(),
  user_id        uuid not null default auth.uid() references auth.users (id) on delete cascade,
  measured_date  date not null default current_date,
  measured_at    date not null default current_date,
  weight_kg      numeric(5,2) check (weight_kg is null or weight_kg between 20 and 400),
  neck_cm        numeric(5,1) check (neck_cm is null or neck_cm between 15 and 80),
  waist_cm       numeric(5,1) check (waist_cm is null or waist_cm between 30 and 250),
  hips_cm        numeric(5,1) check (hips_cm is null or hips_cm between 40 and 250),
  chest_cm       numeric(5,1) check (chest_cm is null or chest_cm between 40 and 250),
  bicep_cm       numeric(5,1) check (bicep_cm is null or bicep_cm between 10 and 80),
  biceps_cm      numeric(5,1) check (biceps_cm is null or biceps_cm between 10 and 80),
  thigh_cm       numeric(5,1) check (thigh_cm is null or thigh_cm between 20 and 120),
  notes          text,
  created_at     timestamptz not null default now()
);

create or replace function public.sync_body_metrics_columns()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
  if new.measured_date is not null then
    new.measured_at := new.measured_date;
  elsif new.measured_at is not null then
    new.measured_date := new.measured_at;
  else
    new.measured_date := current_date;
    new.measured_at := current_date;
  end if;

  if new.bicep_cm is not null then
    new.biceps_cm := new.bicep_cm;
  elsif new.biceps_cm is not null then
    new.bicep_cm := new.biceps_cm;
  end if;

  return new;
end;
$$;

drop trigger if exists trg_sync_body_metrics_columns on public.body_metrics;
create trigger trg_sync_body_metrics_columns
  before insert or update on public.body_metrics
  for each row execute function public.sync_body_metrics_columns();

create index if not exists body_metrics_user_date_idx
  on public.body_metrics (user_id, measured_date desc);

-- 3.8 meals & favorite_meals
create table if not exists public.meals (
  id          uuid primary key default gen_random_uuid(),
  user_id     uuid not null default auth.uid() references auth.users (id) on delete cascade,
  eaten_at    timestamptz not null default now(),
  name        text not null check (char_length(name) between 1 and 160),
  source      public.meal_source not null default 'manual',
  kcal        numeric(7,1) not null default 0 check (kcal >= 0),
  protein     numeric(6,1) not null default 0 check (protein >= 0),
  carbs       numeric(6,1) not null default 0 check (carbs >= 0),
  fat         numeric(6,1) not null default 0 check (fat >= 0),
  items       jsonb,
  raw_input   text,
  ai_notes    text,
  confidence  text check (confidence is null or confidence in ('low', 'medium', 'high')),
  barcode     text,
  photo_path  text,
  created_at  timestamptz not null default now()
);

create index if not exists meals_user_eaten_idx
  on public.meals (user_id, eaten_at desc);

create table if not exists public.favorite_meals (
  id           uuid primary key default gen_random_uuid(),
  user_id      uuid not null default auth.uid() references auth.users (id) on delete cascade,
  name         text not null check (char_length(name) between 1 and 160),
  source       public.meal_source not null default 'favorite',
  kcal         numeric(7,1) not null default 0 check (kcal >= 0),
  protein      numeric(6,1) not null default 0 check (protein >= 0),
  carbs        numeric(6,1) not null default 0 check (carbs >= 0),
  fat          numeric(6,1) not null default 0 check (fat >= 0),
  items        jsonb,
  raw_input    text,
  ai_notes     text,
  use_count    integer not null default 0,
  last_used_at timestamptz,
  created_at   timestamptz not null default now()
);

create index if not exists favorite_meals_user_idx
  on public.favorite_meals (user_id, use_count desc);

-- 3.9 ai_usage_logs
create table if not exists public.ai_usage_logs (
  id          uuid primary key default gen_random_uuid(),
  user_id     uuid not null default auth.uid() references auth.users (id) on delete cascade,
  action      text not null check (char_length(action) between 1 and 64),
  model       text not null check (char_length(model) between 1 and 80),
  created_at  timestamptz not null default now()
);

create index if not exists ai_usage_logs_user_created_idx
  on public.ai_usage_logs (user_id, created_at desc);

-- 3.10 ai_weekly_reports
create table if not exists public.ai_weekly_reports (
  id           uuid primary key default gen_random_uuid(),
  user_id      uuid not null default auth.uid() references auth.users (id) on delete cascade,
  week_start   date not null,
  week_end     date not null,
  model        text not null,
  report_json  jsonb not null,
  created_at   timestamptz not null default now()
);

create index if not exists ai_weekly_reports_user_created_idx
  on public.ai_weekly_reports (user_id, created_at desc);

-- -----------------------------------------------------------------------------
-- 4. Views & RPC Functions
-- -----------------------------------------------------------------------------
create or replace view public.latest_body_weight
with (security_invoker = true) as
  select distinct on (user_id) user_id, measured_at, weight_kg
  from public.body_metrics
  where weight_kg is not null
  order by user_id, measured_date desc, created_at desc;

create or replace function public.get_previous_sets(
  p_exercise_ids uuid[],
  p_exclude_workout uuid default null
)
returns table (
  exercise_id  uuid,
  workout_id   uuid,
  finished_at  timestamptz,
  set_order    integer,
  load_value   numeric,
  reps         integer,
  rir          integer,
  is_warmup    boolean
)
language sql
stable
security invoker
set search_path = public
as $$
  with last_workout as (
    select distinct on (s.exercise_id)
      s.exercise_id, w.id as workout_id, w.finished_at
    from public.workout_sets s
    join public.workouts w on w.id = s.workout_id
    where s.exercise_id = any (p_exercise_ids)
      and w.user_id = (select auth.uid())
      and w.finished_at is not null
      and s.is_completed
      and (p_exclude_workout is null or w.id <> p_exclude_workout)
    order by s.exercise_id, w.finished_at desc
  )
  select s.exercise_id, lw.workout_id, lw.finished_at,
         s.set_order, s.load_value, s.reps, s.rir, s.is_warmup
  from last_workout lw
  join public.workout_sets s
    on s.workout_id = lw.workout_id and s.exercise_id = lw.exercise_id
  where s.is_completed
  order by s.exercise_id, s.exercise_order, s.set_order;
$$;

-- -----------------------------------------------------------------------------
-- 5. Explicit Data API Privileges (Required in Supabase since Oct 30, 2026)
-- -----------------------------------------------------------------------------
grant usage on schema public to anon, authenticated, service_role;

grant select, insert, update, delete on
  public.user_profile,
  public.exercises,
  public.workout_templates,
  public.template_exercises,
  public.workouts,
  public.workout_sets,
  public.body_metrics,
  public.meals,
  public.favorite_meals,
  public.ai_usage_logs,
  public.ai_weekly_reports
to authenticated, service_role;

grant select on public.latest_body_weight to authenticated, service_role;
grant execute on function public.get_previous_sets(uuid[], uuid) to authenticated, service_role;

-- -----------------------------------------------------------------------------
-- 6. Row Level Security (RLS) & Policies
-- -----------------------------------------------------------------------------
alter table public.user_profile       enable row level security;
alter table public.exercises          enable row level security;
alter table public.workout_templates  enable row level security;
alter table public.template_exercises enable row level security;
alter table public.workouts           enable row level security;
alter table public.workout_sets       enable row level security;
alter table public.body_metrics       enable row level security;
alter table public.meals              enable row level security;
alter table public.favorite_meals     enable row level security;
alter table public.ai_usage_logs      enable row level security;
alter table public.ai_weekly_reports  enable row level security;

do $$
declare
  t text;
begin
  foreach t in array array[
    'user_profile', 'workout_templates', 'template_exercises', 'workouts',
    'workout_sets', 'body_metrics', 'meals', 'favorite_meals',
    'ai_usage_logs', 'ai_weekly_reports'
  ]
  loop
    execute format('drop policy if exists "%1$s_select_own" on public.%1$I', t);
    execute format('drop policy if exists "%1$s_insert_own" on public.%1$I', t);
    execute format('drop policy if exists "%1$s_update_own" on public.%1$I', t);
    execute format('drop policy if exists "%1$s_delete_own" on public.%1$I', t);

    execute format(
      'create policy "%1$s_select_own" on public.%1$I for select to authenticated using ((select auth.uid()) = user_id)',
      t
    );
    execute format(
      'create policy "%1$s_insert_own" on public.%1$I for insert to authenticated with check ((select auth.uid()) = user_id)',
      t
    );
    execute format(
      'create policy "%1$s_update_own" on public.%1$I for update to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id)',
      t
    );
    execute format(
      'create policy "%1$s_delete_own" on public.%1$I for delete to authenticated using ((select auth.uid()) = user_id)',
      t
    );
  end loop;
end $$;

-- exercises: authenticated users can read global library + own custom exercises;
-- only owners can insert/update/delete their own custom exercises.
drop policy if exists "exercises_select_global_or_own" on public.exercises;
drop policy if exists "exercises_insert_own" on public.exercises;
drop policy if exists "exercises_update_own" on public.exercises;
drop policy if exists "exercises_delete_own" on public.exercises;

create policy "exercises_select_global_or_own" on public.exercises
  for select to authenticated
  using (user_id is null or (select auth.uid()) = user_id);

create policy "exercises_insert_own" on public.exercises
  for insert to authenticated
  with check ((select auth.uid()) = user_id and is_custom = true);

create policy "exercises_update_own" on public.exercises
  for update to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id and is_custom = true);

create policy "exercises_delete_own" on public.exercises
  for delete to authenticated
  using ((select auth.uid()) = user_id);

-- -----------------------------------------------------------------------------
-- 7. Supabase Storage: private bucket `meal-photos` + per-user folder RLS
-- -----------------------------------------------------------------------------
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
  'meal-photos',
  'meal-photos',
  false,
  2097152,
  array['image/jpeg', 'image/png', 'image/webp']
)
on conflict (id) do update set
  public = excluded.public,
  file_size_limit = excluded.file_size_limit,
  allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists "meal_photos_select_own" on storage.objects;
drop policy if exists "meal_photos_insert_own" on storage.objects;
drop policy if exists "meal_photos_update_own" on storage.objects;
drop policy if exists "meal_photos_delete_own" on storage.objects;

create policy "meal_photos_select_own" on storage.objects
  for select to authenticated
  using (
    bucket_id = 'meal-photos'
    and (storage.foldername(name))[1] = (select auth.uid())::text
  );

create policy "meal_photos_insert_own" on storage.objects
  for insert to authenticated
  with check (
    bucket_id = 'meal-photos'
    and (storage.foldername(name))[1] = (select auth.uid())::text
  );

create policy "meal_photos_update_own" on storage.objects
  for update to authenticated
  using (
    bucket_id = 'meal-photos'
    and (storage.foldername(name))[1] = (select auth.uid())::text
  )
  with check (
    bucket_id = 'meal-photos'
    and (storage.foldername(name))[1] = (select auth.uid())::text
  );

create policy "meal_photos_delete_own" on storage.objects
  for delete to authenticated
  using (
    bucket_id = 'meal-photos'
    and (storage.foldername(name))[1] = (select auth.uid())::text
  );

-- -----------------------------------------------------------------------------
-- 8. Global Polish Exercise Library Seed (43 exercises)
-- -----------------------------------------------------------------------------
insert into public.exercises (name, load_unit, primary_muscles, secondary_muscles, equipment_note, is_custom)
values
  -- Klatka
  ('Wyciskanie sztangi na ławce płaskiej',      'kg',      '{chest}',                        '{front_delts,triceps}',             'Sztanga olimpijska', false),
  ('Wyciskanie sztangi na ławce skośnej',       'kg',      '{chest,front_delts}',            '{triceps}',                         'Ławka 30–45°', false),
  ('Wyciskanie hantli na ławce płaskiej',       'kg',      '{chest}',                        '{front_delts,triceps}',             'Ciężar jednej hantli', false),
  ('Wyciskanie hantli na ławce skośnej',        'kg',      '{chest,front_delts}',            '{triceps}',                         'Ciężar jednej hantli, ławka 30°', false),
  ('Rozpiętki na bramie',                       'plates',  '{chest}',                        '{front_delts}',                     'Brama, uchwyty pojedyncze', false),
  ('Butterfly (maszyna)',                       'plates',  '{chest}',                        '{front_delts}',                     'Maszyna Pec Deck', false),
  ('Pompki na poręczach (dipy)',                'bw_plus', '{chest,triceps}',                '{front_delts}',                     'Poręcze, pas z obciążeniem', false),
  -- Plecy
  ('Podciąganie nachwytem',                     'bw_plus', '{lats}',                         '{biceps,upper_back,forearms}',      'Drążek, pas z obciążeniem', false),
  ('Podciąganie podchwytem',                    'bw_plus', '{lats,biceps}',                  '{upper_back,forearms}',             'Drążek, pas z obciążeniem', false),
  ('Ściąganie drążka wyciągu górnego',          'plates',  '{lats}',                         '{biceps,upper_back}',               'Wyciąg górny, drążek szeroki', false),
  ('Wiosłowanie sztangą w opadzie',             'kg',      '{upper_back,lats}',              '{biceps,rear_delts,lower_back}',    'Sztanga olimpijska', false),
  ('Wiosłowanie hantlem jednorącz',             'kg',      '{lats,upper_back}',              '{biceps,rear_delts}',               'Ławka płaska', false),
  ('Wiosłowanie na wyciągu dolnym siedząc',     'plates',  '{upper_back,lats}',              '{biceps,rear_delts}',               'Wyciąg dolny, uchwyt V', false),
  ('Martwy ciąg klasyczny',                     'kg',      '{lower_back,glutes,hamstrings}', '{quads,traps,forearms}',            'Sztanga olimpijska', false),
  ('Pullover na wyciągu górnym',                'plates',  '{lats}',                         '{triceps,chest}',                   'Brama, drążek prosty lub sznur', false),
  ('Szrugsy z hantlami',                        'kg',      '{traps}',                        '{forearms}',                        'Ciężar jednej hantli', false),
  -- Barki
  ('Wyciskanie żołnierskie (OHP)',              'kg',      '{front_delts}',                  '{side_delts,triceps,upper_back}',   'Sztanga, stojąc', false),
  ('Wyciskanie hantli nad głowę siedząc',       'kg',      '{front_delts}',                  '{side_delts,triceps}',              'Ławka z oparciem 90°', false),
  ('Wznosy hantli bokiem',                      'kg',      '{side_delts}',                   '{traps}',                           'Ciężar jednej hantli', false),
  ('Wznosy bokiem na wyciągu',                  'plates',  '{side_delts}',                   '{traps}',                           'Wyciąg dolny, uchwyt pojedynczy', false),
  ('Face pull',                                 'plates',  '{rear_delts}',                   '{upper_back,traps}',                'Brama, sznur', false),
  ('Odwrotne rozpiętki na maszynie',            'plates',  '{rear_delts}',                   '{upper_back}',                      'Maszyna Pec Deck (odwrotnie)', false),
  -- Biceps
  ('Uginanie ramion ze sztangą',                'kg',      '{biceps}',                       '{forearms}',                        'Sztanga prosta lub łamana', false),
  ('Uginanie ramion z hantlami z supinacją',    'kg',      '{biceps}',                       '{forearms}',                        'Ciężar jednej hantli', false),
  ('Uginanie młotkowe',                         'kg',      '{biceps,forearms}',              '{}',                                'Ciężar jednej hantli', false),
  ('Uginanie ramion na wyciągu dolnym',         'plates',  '{biceps}',                       '{forearms}',                        'Wyciąg dolny, drążek prosty', false),
  -- Triceps
  ('Prostowanie ramion na wyciągu górnym',      'plates',  '{triceps}',                      '{}',                                'Brama, sznur', false),
  ('Prostowanie ramion nad głową na wyciągu',   'plates',  '{triceps}',                      '{}',                                'Brama, sznur, tyłem do wyciągu', false),
  ('Wyciskanie francuskie sztangą łamaną',      'kg',      '{triceps}',                      '{}',                                'Sztanga łamana, ławka płaska', false),
  ('Wyciskanie sztangi wąskim chwytem',         'kg',      '{triceps}',                      '{chest,front_delts}',               'Sztanga olimpijska', false),
  -- Nogi
  ('Przysiad ze sztangą',                       'kg',      '{quads,glutes}',                 '{hamstrings,adductors,lower_back}', 'Sztanga na plecach, klatka', false),
  ('Rumuński martwy ciąg',                      'kg',      '{hamstrings,glutes}',            '{lower_back,forearms}',             'Sztanga lub hantle', false),
  ('Wypychanie na suwnicy (leg press)',         'kg',      '{quads,glutes}',                 '{hamstrings,adductors}',            'Suwnica 45°, obciążenie bez sanek', false),
  ('Wyprosty nóg na maszynie',                  'plates',  '{quads}',                        '{}',                                'Maszyna do wyprostów', false),
  ('Uginanie nóg leżąc na maszynie',            'plates',  '{hamstrings}',                   '{calves}',                          'Maszyna do uginania leżąc', false),
  ('Wykroki z hantlami',                        'kg',      '{quads,glutes}',                 '{hamstrings,adductors}',            'Ciężar jednej hantli', false),
  ('Przysiad bułgarski',                        'kg',      '{quads,glutes}',                 '{hamstrings,adductors}',            'Ciężar jednej hantli, ławka', false),
  ('Hip thrust ze sztangą',                     'kg',      '{glutes}',                       '{hamstrings}',                      'Sztanga, ławka, podkładka', false),
  ('Wspięcia na palce stojąc',                  'kg',      '{calves}',                       '{}',                                'Maszyna lub suwnica Smitha', false),
  -- Brzuch
  ('Allahy (spięcia na wyciągu klęcząc)',       'plates',  '{abs}',                          '{obliques}',                        'Wyciąg górny, sznur', false),
  ('Unoszenie nóg w zwisie',                    'bw_plus', '{abs}',                          '{obliques,forearms}',               'Drążek', false),
  ('Kółko do brzucha (ab wheel)',               'bw_plus', '{abs}',                          '{obliques,lats}',                   'Kółko, z kolan lub stojąc', false),
  ('Pallof press',                              'plates',  '{obliques}',                     '{abs}',                             'Brama, uchwyt pojedynczy, bokiem', false)
on conflict do nothing;
