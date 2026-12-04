create extension if not exists pgcrypto with schema extensions;

create table if not exists public.profiles (
    id uuid primary key references auth.users (id) on delete cascade,
    full_name text not null check (length(btrim(full_name)) between 2 and 150),
    email text not null unique,
    phone text,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create table if not exists public.student_details (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null unique references auth.users (id) on delete cascade,
    student_id text not null unique check (length(btrim(student_id)) between 1 and 64),
    department text not null check (length(btrim(department)) between 1 and 120),
    semester integer not null check (semester between 1 and 16),
    registration_date date not null default current_date,
    approval_status text not null default 'Pending'
        check (approval_status in ('Pending', 'Approved', 'Rejected')),
    rejection_reason text,
    gender text,
    date_of_birth date,
    phone text,
    address text,
    program text not null default 'Bachelor',
    username text unique,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    constraint rejected_applications_require_reason
        check (approval_status <> 'Rejected' or nullif(btrim(rejection_reason), '') is not null)
);

create table if not exists public.admin_details (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null unique references auth.users (id) on delete cascade,
    full_name text not null,
    email text not null unique,
    created_at timestamptz not null default now()
);

create table if not exists public.user_notifications (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users (id) on delete cascade,
    title text not null,
    message text not null,
    read_at timestamptz,
    created_at timestamptz not null default now()
);

create index if not exists student_details_status_registration_idx
    on public.student_details (approval_status, registration_date desc);
create index if not exists student_details_department_idx
    on public.student_details (department);
create index if not exists user_notifications_user_created_idx
    on public.user_notifications (user_id, created_at desc);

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

drop trigger if exists profiles_set_updated_at on public.profiles;
create trigger profiles_set_updated_at
before update on public.profiles
for each row execute function public.set_updated_at();

drop trigger if exists student_details_set_updated_at on public.student_details;
create trigger student_details_set_updated_at
before update on public.student_details
for each row execute function public.set_updated_at();
revoke all on function public.set_updated_at() from public, anon, authenticated;

create or replace function public.handle_new_auth_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    display_name text;
    student_number text;
begin
    display_name := coalesce(
        nullif(btrim(new.raw_user_meta_data ->> 'full_name'), ''),
        nullif(split_part(coalesce(new.email, ''), '@', 1), ''),
        'Student'
    );

    insert into public.profiles (id, full_name, email, phone)
    values (new.id, display_name, new.email, nullif(new.raw_user_meta_data ->> 'phone', ''))
    on conflict (id) do update
        set full_name = excluded.full_name,
            email = excluded.email,
            phone = excluded.phone;

    if new.raw_app_meta_data ->> 'role' = 'admin' then
        insert into public.admin_details (user_id, full_name, email)
        values (new.id, display_name, new.email)
        on conflict (user_id) do nothing;
    elsif new.raw_user_meta_data ->> 'role' = 'student' then
        student_number := nullif(btrim(new.raw_user_meta_data ->> 'student_id'), '');
        if student_number is null then
            raise exception 'Student registration requires a student_id';
        end if;

        insert into public.student_details (
            user_id,
            student_id,
            department,
            semester,
            approval_status,
            phone,
            username
        )
        values (
            new.id,
            student_number,
            nullif(btrim(new.raw_user_meta_data ->> 'department'), ''),
            coalesce(nullif(new.raw_user_meta_data ->> 'semester', '')::integer, 1),
            'Pending',
            nullif(new.raw_user_meta_data ->> 'phone', ''),
            nullif(btrim(new.raw_user_meta_data ->> 'username'), '')
        );
    end if;

    return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
after insert on auth.users
for each row execute function public.handle_new_auth_user();
revoke all on function public.handle_new_auth_user() from public, anon, authenticated;

create or replace function public.sync_auth_user_profile()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    update public.profiles
    set email = new.email,
        full_name = coalesce(
            nullif(btrim(new.raw_user_meta_data ->> 'full_name'), ''),
            full_name
        ),
        phone = coalesce(
            nullif(new.raw_user_meta_data ->> 'phone', ''),
            phone
        )
    where id = new.id;
    return new;
end;
$$;

drop trigger if exists on_auth_user_updated on auth.users;
create trigger on_auth_user_updated
after update of email, raw_user_meta_data on auth.users
for each row execute function public.sync_auth_user_profile();
revoke all on function public.sync_auth_user_profile() from public, anon, authenticated;

create or replace function public.notify_admin_new_student()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    insert into public.user_notifications (user_id, title, message)
    select admin.user_id,
           'New student application',
           coalesce(profile.full_name, 'A student') || ' submitted an application.'
    from public.admin_details as admin
    left join public.profiles as profile on profile.id = new.user_id;
    return new;
end;
$$;

drop trigger if exists student_details_notify_admins on public.student_details;
create trigger student_details_notify_admins
after insert on public.student_details
for each row execute function public.notify_admin_new_student();
revoke all on function public.notify_admin_new_student() from public, anon, authenticated;

create or replace function public.notify_student_application_review()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    display_name text;
begin
    if old.approval_status = 'Pending' and new.approval_status in ('Approved', 'Rejected') then
        select full_name into display_name
        from public.profiles
        where id = new.user_id;

        insert into public.user_notifications (user_id, title, message)
        values (
            new.user_id,
            case new.approval_status
                when 'Approved' then 'Application approved'
                else 'Application rejected'
            end,
            coalesce(display_name, 'Your application') ||
                case new.approval_status
                    when 'Approved' then ' was approved.'
                    else ' was rejected. Open the app to view the reason.'
                end
        );
    end if;
    return new;
end;
$$;

drop trigger if exists student_details_notify_reviewed_student on public.student_details;
create trigger student_details_notify_reviewed_student
after update of approval_status on public.student_details
for each row execute function public.notify_student_application_review();
revoke all on function public.notify_student_application_review() from public, anon, authenticated;

create or replace function public.is_admin()
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select exists (
        select 1
        from public.admin_details
        where user_id = (select auth.uid())
    );
$$;

revoke all on function public.is_admin() from public, anon;
grant execute on function public.is_admin() to authenticated;

alter table public.profiles enable row level security;
alter table public.student_details enable row level security;
alter table public.admin_details enable row level security;
alter table public.user_notifications enable row level security;

drop policy if exists "Users read own or admin profiles" on public.profiles;
create policy "Users read own or admin profiles"
on public.profiles for select to authenticated
using ((select auth.uid()) = id or (select public.is_admin()));

drop policy if exists "Users update own or admin profiles" on public.profiles;
create policy "Users update own or admin profiles"
on public.profiles for update to authenticated
using ((select auth.uid()) = id or (select public.is_admin()))
with check ((select auth.uid()) = id or (select public.is_admin()));

drop policy if exists "Users read own or admin student details" on public.student_details;
create policy "Users read own or admin student details"
on public.student_details for select to authenticated
using ((select auth.uid()) = user_id or (select public.is_admin()));

drop policy if exists "Users update permitted own student details" on public.student_details;
create policy "Users update permitted own student details"
on public.student_details for update to authenticated
using ((select auth.uid()) = user_id or (select public.is_admin()))
with check ((select auth.uid()) = user_id or (select public.is_admin()));

drop policy if exists "Admins read admin details" on public.admin_details;
create policy "Admins read admin details"
on public.admin_details for select to authenticated
using ((select auth.uid()) = user_id or (select public.is_admin()));

drop policy if exists "Users read own notifications" on public.user_notifications;
create policy "Users read own notifications"
on public.user_notifications for select to authenticated
using ((select auth.uid()) = user_id);

drop policy if exists "Users mark own notifications read" on public.user_notifications;
create policy "Users mark own notifications read"
on public.user_notifications for update to authenticated
using ((select auth.uid()) = user_id)
with check ((select auth.uid()) = user_id);

revoke all on public.profiles, public.student_details, public.admin_details, public.user_notifications
    from public, anon, authenticated;
grant select on public.profiles, public.student_details, public.admin_details to authenticated;
grant select on public.user_notifications to authenticated;
grant update (read_at) on public.user_notifications to authenticated;
grant update (full_name, phone) on public.profiles to authenticated;
grant update (
    student_id,
    department,
    semester,
    gender,
    date_of_birth,
    phone,
    address,
    program,
    username
) on public.student_details to authenticated;

comment on table public.profiles is 'Public user profile data; authentication credentials remain in auth.users.';
comment on table public.student_details is 'Student registration records; approval status can only be changed by trusted review functions.';
comment on table public.admin_details is 'Admin allowlist managed only by project administrators.';
comment on table public.user_notifications is 'User-scoped notifications; only the owner can read or mark them read.';
