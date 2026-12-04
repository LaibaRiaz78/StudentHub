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
    values (
        new.id,
        display_name,
        new.email,
        nullif(btrim(new.raw_user_meta_data ->> 'phone'), '')
    )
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
            gender,
            date_of_birth,
            phone,
            address,
            program,
            username
        )
        values (
            new.id,
            student_number,
            nullif(btrim(new.raw_user_meta_data ->> 'department'), ''),
            coalesce(nullif(new.raw_user_meta_data ->> 'semester', '')::integer, 1),
            'Pending',
            nullif(btrim(new.raw_user_meta_data ->> 'gender'), ''),
            nullif(btrim(new.raw_user_meta_data ->> 'date_of_birth'), '')::date,
            nullif(btrim(new.raw_user_meta_data ->> 'phone'), ''),
            nullif(btrim(new.raw_user_meta_data ->> 'address'), ''),
            coalesce(nullif(btrim(new.raw_user_meta_data ->> 'program'), ''), 'Bachelor'),
            nullif(btrim(new.raw_user_meta_data ->> 'username'), '')
        );
    end if;

    return new;
end;
$$;

revoke all on function public.handle_new_auth_user() from public, anon, authenticated;
