do $$
declare
    invalid_count bigint;
begin
    select count(*)
    into invalid_count
    from public.student_details
    where semester not between 1 and 8;

    if invalid_count > 0 then
        raise exception 'Cannot restrict student_details.semester to 1-8: % existing record(s) are outside that range.',
            invalid_count
            using errcode = '23514',
                  hint = 'Review the affected student records before reapplying this migration.';
    end if;
end;
$$;

alter table public.student_details
    drop constraint if exists student_details_semester_check;

alter table public.student_details
    add constraint student_details_semester_check
    check (semester between 1 and 8);
