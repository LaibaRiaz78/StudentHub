# StudentHub Supabase setup

The Android app connects directly to Supabase using the Kotlin SDK. The `server/`
directory is the old MySQL scaffold and is not used by the app after this migration.
Do not run it as part of the Supabase setup.

## 1. Create and configure a Supabase project

1. Create a Supabase project and note its project URL and **publishable key** from
   **Project Settings → API**. This Android configuration accepts the current
   `sb_publishable_...` key.
2. In **Authentication → Providers → Email**, enable email/password sign-in. Choose
   whether new accounts must confirm their email. If confirmation is enabled, users
   must verify their address before they can sign in.
   In **Authentication → URL Configuration → Redirect URLs**, allow
   `com.example.studenthub://auth-callback/password-reset` for password recovery.
   The Android recovery client uses PKCE for this callback; the regular
   sign-in/registration client retains its existing authentication flow. The
   recovery client stores its PKCE verifier persistently and waits for that write
   before the reset-email request completes.

   Email delivery limits and SMTP settings are managed by Supabase, not by the
   Android app or the checked-in `supabase/config.toml`. If password recovery
   returns `Email rate limit exceeded`, stop retrying and check
   **Authentication → Rate Limits** and the project's email provider/SMTP
   configuration in the Dashboard. Confirm the sender/domain is verified and
   review provider delivery limits and logs. Do not disable email confirmation or
   raise limits to bypass provider throttling; use the supported password-reset
   flow after the limit window expires.
3. Install the Supabase CLI on Windows. The official Windows package manager is
   Scoop. If `scoop --version` fails, install Scoop from its official instructions
   at https://scoop.sh/ first. Then run:

   ```powershell
   scoop --version
   scoop bucket add supabase https://github.com/supabase/scoop-bucket.git
   scoop install supabase
   supabase --version
   ```

4. Authenticate and link this existing workspace to your Supabase project:

   ```powershell
   supabase login
   supabase projects list
   supabase link --project-ref YOUR_PROJECT_REF
   ```

   `supabase login` opens the browser-based sign-in. Do not put an access token on a
   command line or paste one into chat. Find `YOUR_PROJECT_REF` in the dashboard URL.
   Linking may prompt for the database password; enter it only into the CLI prompt.
   The CLI stores credentials using Windows' native credential storage when available.

## 2. Configure Android's public client key

Open the user-level Gradle properties file. This keeps the project URL and public
publishable key out of source control and lets you rotate/change them without
changing application logic:

```powershell
$gradleProperties = Join-Path $HOME ".gradle\gradle.properties"
New-Item -ItemType Directory -Force -Path (Split-Path $gradleProperties) | Out-Null
if (-not (Test-Path $gradleProperties)) {
    New-Item -ItemType File -Path $gradleProperties | Out-Null
}
notepad $gradleProperties
```

Add or update these entries in Notepad using the project URL and **Publishable Key**
from **Supabase Dashboard → Project Settings → API**:

```properties
SUPABASE_URL=https://YOUR_PROJECT_REF.supabase.co
SUPABASE_PUBLISHABLE_KEY=sb_publishable_YOUR_KEY
```

Save and close Notepad, then build:

```powershell
.\gradlew.bat :app:assembleDebug
```

Only a publishable key belongs in this Android configuration. Never put a Supabase
Secret Key or legacy service-role key in Gradle properties, Kotlin, resources, Git,
or an APK.

## 3. Validate the existing migration locally

The existing migration
[`supabase/migrations/202612030001_studenthub.sql`](supabase/migrations/202612030001_studenthub.sql)
creates `profiles`, `student_details`, `admin_details`, and `user_notifications`,
their relationships and indexes, auth/profile/notification triggers, grants, and
RLS policies. Do not replace or rename this migration during setup.

The follow-up migration
[`supabase/migrations/202612070001_limit_student_semesters_to_8.sql`](supabase/migrations/202612070001_limit_student_semesters_to_8.sql)
checks for existing `student_details` rows outside semesters 1–8 before replacing
the semester constraint. It fails without changing student records if any are
found; review and resolve those records separately before applying the migration.

For a complete local database and Edge Function test, install Docker Desktop (the
Supabase local stack runs in containers). Docker is not required merely to deploy to
a hosted project, but without it the local migration reset and function smoke tests
below cannot run.

If `winget` is available, install Docker Desktop from an elevated PowerShell terminal:

```powershell
winget --version
winget install --exact --id Docker.DockerDesktop
```

Start Docker Desktop and wait for it to report that its engine is running. Then from
the StudentHub project root, start the local Supabase stack and replay the migrations
from an empty **local** database:

```powershell
supabase start
supabase db reset
supabase db lint
```

`supabase db reset` deletes and recreates only the local Supabase database. It does
not reset the linked hosted project. Review the migration output and stop here if
any migration or lint error appears. Do not use `supabase init` or `supabase init
--force`: this project already has its Supabase configuration and migration files.

In another PowerShell window, validate both function entry points:

```powershell
deno check supabase\functions\review-student\index.ts supabase\functions\delete-account\index.ts
deno fmt --check supabase\functions
deno lint supabase\functions
```

Then run the local functions:

```powershell
supabase functions serve
```

Use disposable local student/admin test accounts to smoke-test `review-student`
(admin request succeeds; student request is denied; rejection requires a reason)
and `delete-account` (only the owner's student account or an admin-targeted student
can be deleted). Never test deletion with a production account. Local Supabase
provides its own test API keys and Edge Function server-side key; do not copy any
Secret Key into Android settings or chat.

## 4. Review the linked hosted project before applying migrations

After linking, check migration history:

```powershell
supabase migration list --linked
```

Also inspect the hosted project's existing tables, migration history, and RLS in the
Supabase Dashboard SQL Editor. Do not deploy until the target is confirmed:

```sql
select table_name
from information_schema.tables
where table_schema = 'public'
order by table_name;

select schemaname, tablename, rowsecurity
from pg_tables
where schemaname = 'public'
order by tablename;
```

For a **confirmed empty project** with no conflicting schema or migration history,
preview exactly what the existing migration will apply:

```powershell
supabase db push --dry-run
```

Review the dry-run output against
[`202612030001_studenthub.sql`](supabase/migrations/202612030001_studenthub.sql).
Only after that review, apply the database migration:

```powershell
supabase db push
supabase migration list --linked
```

If the hosted project already has tables, policies, or SQL applied outside the CLI,
**stop before `db push`**. Preserve all existing migrations. Inspect the remote
migration history/schema and create/review a baseline or reconciliation migration
before pushing. `supabase db pull --remote` generates a local migration from remote
state; do not run it blindly or overwrite the StudentHub migration. Review and retain
all generated files before continuing:

```powershell
supabase db pull --remote
```

Do not both run the SQL manually and push the same unapplied migration.

## 5. Configure the administrator

Create the administrator account in **Authentication → Users → Add user**.
Do not add an admin-registration option to the Android app. Then run the following
in the SQL Editor, replacing the email and name:

```sql
insert into public.admin_details (user_id, full_name, email)
select id, 'StudentHub Administrator', email
from auth.users
where lower(email) = lower('admin@example.edu')
on conflict (user_id) do update
set full_name = excluded.full_name,
    email = excluded.email;
```

Only users present in `admin_details` receive admin read access and can pass the
server-side admin check. Do not rely on editable user metadata or Android-side role
checks for authorization.

## 6. Deploy the reviewed migration and Edge Functions

The Edge Functions read the project URL and platform-managed default Secret Key from
the trusted Supabase runtime (`SUPABASE_SECRET_KEYS`). A legacy server-side
service-role environment variable is supported for older runtimes. Supabase provides
these keys to Edge Functions; do not paste a Secret Key into chat, a command line,
Kotlin, local Android Gradle properties, or a checked-in file. No extra secret needs
to be added for this implementation.

After you have reviewed the remote schema and completed the database migration,
deploy the two functions separately:

```powershell
supabase functions deploy review-student
```

Confirm the deploy command succeeds in the CLI/Dashboard, then deploy deletion:

```powershell
supabase functions deploy delete-account
```

`review-student` verifies the caller's Auth JWT and admin allowlist membership before
updating a pending application. `delete-account` only permits a student to delete
their own account, or an authorized administrator to delete a student account. It
uses the platform-provided secret key only inside the Edge Function to delete the
Auth user; foreign-key cascades remove associated records.

## 7. Verify the hosted deployment

Check the CLI migration history and both function deployments:

```powershell
supabase migration list --linked
```

In the Supabase Dashboard, open **Edge Functions** and confirm both functions are
listed with a successful deployment. Open **SQL Editor** and verify required tables,
RLS enablement, and policies:

```sql
select n.nspname as schema_name, c.relname as table_name, c.relrowsecurity as rls_enabled
from pg_class c
join pg_namespace n on n.oid = c.relnamespace
where n.nspname = 'public'
  and c.relname in ('profiles', 'student_details', 'admin_details', 'user_notifications')
  and c.relkind = 'r'
order by c.relname;

select schemaname, tablename, policyname, roles, cmd, qual, with_check
from pg_policies
where schemaname = 'public'
  and tablename in ('profiles', 'student_details', 'admin_details', 'user_notifications')
order by tablename, policyname;
```

Expect all four tables to report `rls_enabled = true`, and review the returned
policies to ensure they match the migration. Then perform these application checks:

1. Register with a new student email, unique student ID, department, username, and
   password. Confirm an Auth user, profile, and `Pending` student row are created.
2. Confirm a notification is created for admins when a new student application is
   submitted.
3. If email confirmation is on, confirm the address and then sign in with the email
   and password. The login field accepts the registered email (not username).
4. Confirm student login routes to the Pending screen; verify that the student row
   and profile persist in PostgreSQL.
5. Try opening the approved dashboard as a pending student and confirm it is blocked.
6. Sign in with the provisioned admin and verify all students and status filters,
   including records beyond the first 1,000-row API page if applicable.
7. Approve a pending application and verify its status changes to Approved.
8. Reject another pending application with a reason and verify the status, reason,
   and student notification.
9. Log in as each reviewed student and verify routing and rejection-reason display.
10. As a student, verify another student's records are inaccessible and a direct
    update of `approval_status` is denied.
11. Verify each user's notifications are private and can be marked read.
12. Edit a student profile, restart the app to verify the session persists, then log
    out and verify the session is cleared.
13. Delete a disposable student and verify the Auth user, profile, and student row
    are removed; verify an admin cannot delete itself from the app.
14. Confirm both deployed functions reject calls without a valid user session and
    that a non-admin cannot approve or reject students.

Do not use a real student account for destructive deletion testing.

## Workspace deployment status

The current workspace does not have the Supabase CLI or Docker CLI installed, and no
project reference, access token, URL, or publishable key is configured. No project
has been linked and nothing has been deployed. Install the CLI/Docker, authenticate,
set the project reference, and follow the migration/function commands above.
