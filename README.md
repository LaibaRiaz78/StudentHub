# StudentHub

## Demo Accounts

These are temporary test accounts for the linked StudentHub Supabase project.
All student identities and records below are DEMO data.

### Administrator

| Name | Email | Username | Role | Auth status |
| --- | --- | --- | --- | --- |
| Saira Riaz | Sairariaz@gmail.com | SairaRiaz_2006 | Admin | Confirmed |

### Demo students

| Name | Email | Username | Student ID | Department | Semester | Role | Auth status | Application status |
| --- | --- | --- | --- | --- | ---: | --- | --- | --- |
| Ayesha Khan | ayesha.khan.demo@example.com | ayesha_khan_demo | DEMO-2026-001 | Computer Science | 3 | Student (DEMO) | Confirmed | Approved |
| Hamza Ahmed | hamza.ahmed.demo@example.com | hamza_ahmed_demo | DEMO-2026-002 | Software Engineering | 4 | Student (DEMO) | Confirmed | Approved |

### Login and workflow testing

1. Configure the app's Supabase project URL and publishable key as described in
   [SUPABASE_SETUP.md](SUPABASE_SETUP.md), then install and launch the app.
2. Sign in with an **email address** and its temporary password from the
   Git-ignored local file `TEST_CREDENTIALS.local.md`. The app authenticates with
   email; usernames are account identifiers, not login credentials.
3. Use the administrator account to test the admin dashboard and administrative
   screens. Use any approved demo student account to test the student dashboard.
4. These accounts were auto-confirmed for testing. The student emails use the
   reserved `example.com` domain and are not intended for real email delivery.

The local credential file contains temporary passwords only. Do not commit it,
share it, or use these accounts in production.
