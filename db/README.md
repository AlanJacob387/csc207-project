# Hosted database (Supabase)

The app keeps accounts, teams, events, attendance, RSVP responses, announcements, event notifications, parent links and absence notices in a Supabase Postgres database, reached over its REST API (PostgREST). The local JSON file is still used when no database is configured, so a fresh clone runs without any setup.

## 1. Create the project

1. Sign in at <https://supabase.com/dashboard> (GitHub or Google; the free plan
   needs no card).
2. **New project**: pick your organization, name it `team`, choose a
   region close to you, and set a database password. Save that password in your
   password manager - it is for direct SQL access only, the app never uses it.
3. Wait until provisioning finishes (a minute or two).

## 2. Copy the two values the app needs

| Value | Where | Looks like |
|---|---|---|
| Data API URL | Dashboard -> **Integrations -> Data API** | `https://<project-ref>.supabase.co` |
| Publishable key | Dashboard -> **Settings -> API Keys** | `sb_publishable_...` |

The Data API panel prints the REST URL with `/rest/v1` on the end. Either form
works in `TEAM_DB_URL`: the client and `probe.ps1` both drop a trailing
`/rest/v1` (and any trailing slash), so nobody has to trim it by hand. The suffix
only matters if you build a request yourself, for example with
`Invoke-RestMethod`; `.../rest/v1/rest/v1/users` then answers 404 for every table.

Use the **publishable** key, never the secret key. Supabase is retiring the old
`anon` / `service_role` keys, and a secret key bypasses Row Level Security, so it
must never be shipped in a desktop application.

## 3. Create the tables

Open the **SQL Editor**, paste the whole of [`schema.sql`](schema.sql), and run
it. It is safe to re-run.

Besides the tables, the schema creates one function, `save_event_with_notification`.
The app saves every event through it, so an event change and its entry in the
notifications feed are written in one transaction. A project set up before the
function was added must run `schema.sql` again. Until then, creating, editing or
cancelling an event fails with "The database has no save_event_with_notification
function. Run db/schema.sql again in the Supabase SQL Editor." Reads are not
affected.

A `404 Not Found` on every table means one of two things, and [`probe.ps1`](probe.ps1)
tells them apart:

```powershell
./db/probe.ps1
```

| Probe output | Meaning | Fix |
|---|---|---|
| `auth health 200`, `rest root 401`, tables `404` | The project is fine, the schema is missing from it | Run `schema.sql` in **this** project's SQL Editor, then `notify pgrst, 'reload schema';` |
| `auth health 200`, `rest root 404` | The Data API is switched off | **Integrations -> Data API -> Enable** |
| `auth health` fails | Wrong URL, or the free project is paused | Check the project ref; resume the project |

On a working project the probe prints a 200 with `[]` for each table it
probes. Two lines look like errors but are healthy:

- `rest root -> HTTP 401 {"message":"Secret API key required"}`: that route only
  accepts a secret key, so a 401 proves PostgREST is running and the project ref
  is right.
- `auth health -> HTTP 401 {"message":"No API key found in request"}` from an
  older copy of the script: the gateway wants the `apikey` header there too. The
  current script sends it.

Check that the tables exist independently of the REST layer:

```sql
select table_schema, table_name
from information_schema.tables
where table_name in ('users', 'teams', 'events', 'attendance', 'announcements',
                     'parent_links', 'absence_notices', 'event_notifications',
                     'rsvps')
order by table_name;
```

Nine rows in public means the schema is there and only the REST cache or the Data API setting is behind. Add and table_schema = 'public' if you want to be strict: an unfiltered search also matches auth.users, which every Supabase project has, so ten rows is the healthy answer rather than a stray table.


Check that it worked:

```sql
select tablename, rowsecurity from pg_tables where schemaname = 'public';
select tablename, policyname from pg_policies where schemaname = 'public';
```

Every application table must show `rowsecurity = true`. Each table has select, insert and update policies; `parent_links` additionally has a delete policy.

## 4. Connect the app (no terminal needed)

Start the app (`./gradlew run`, or a packaged build), click **Database settings**
on the sign-in page, paste the project URL and the publishable key, press **Test
connection**, then **Save**. The settings are written to

```text
Windows       %USERPROFILE%\.team\database.properties
macOS / Linux ~/.team/database.properties
```

and are used on every later start. They live outside the repository, so the key
never reaches git. Restart the app after saving: the store is chosen once, when
the app starts.

Settings saved before the app was renamed TEAM are in `.team-sports` instead of
`.team`. The app still reads that file while there is no file in `.team`, so
there is nothing to move. The next **Save** writes to `.team`.

With no settings at all the app uses `data/app-data.json`, which is what the unit
tests and an offline demo use. The sign-in page always shows which store is live,
so nobody has to guess.

### Overriding from a terminal (CI, or a one-off run)

The environment wins over the saved file:

```powershell
$env:TEAM_DB_URL = 'https://<project-ref>.supabase.co'
$env:TEAM_DB_KEY = 'sb_publishable_...'
./gradlew run
```

`-Dteam.db.url=...` and `-Dteam.db.key=...` work the same way, one step lower
in the order. The names from before the rename (`TEAMSPORTS_DB_URL`,
`TEAMSPORTS_DB_KEY`, `-Dteamsports.db.url`, `-Dteamsports.db.key`) still work
when the new ones are not set.

### Checking the database itself (optional)

```powershell
Invoke-RestMethod -Uri "https://<project-ref>.supabase.co/rest/v1/users?select=username" -Headers @{ apikey = 'sb_publishable_...' }
```

An empty array means the table exists, the key works and the policies allow the
read. Demo accounts appear after the first app run.

## 5. Keep it awake

A free-plan project is **paused after 7 days without activity**, and a paused
project cannot answer the REST API. A few requests a day are enough; visiting
the dashboard also counts. If it does pause, the dashboard shows a **Resume
project** button, and the data is kept for a year.

A paused project does **not** silently switch the app to its local file: the app
still opens on the sign-in page and shows `Could not reach the account store: …`
there, because two people who believe they share data should not quietly diverge.
Resume the project and the app works again.

## Attendance, RSVP and player statistics

Both the local JSON store and the hosted database support the L2 attendance, RSVP, attendance history and statistics use cases.

Attendance records are identified by the composite key (`eventId`, `playerUsername`). Saving a roster performs a single bulk upsert in the hosted store and preserves historical attendance records for players no longer included in the current roster.

Attendance corrections update the existing record's status and performance notes. RSVP responses are stored separately from actual attendance and use the same composite key. The database accepts YES, NO and legacy MAYBE responses, although the current application only allows players to submit YES or NO.

Existing Supabase projects must apply the updated `schema.sql` before using these features. This must be done by the database owner through the SQL Editor; the application's publishable key cannot modify the schema.

The L2 store contract tests verify consistent behaviour across both persistence implementations. Hosted integration has also been manually verified against a separate Supabase test project.

## Security notes

- Row Level Security is on for every application table. Policies grant select,
  insert and update. The `parent_links` table also permits deletion so family
  links can be removed. Accounts are deactivated rather than deleted.
- Anyone who extracts the publishable key has the same access the app has. That
  is acceptable only because accounts store a PBKDF2 hash rather than a
  password, and because the data is a course project's demo data.
- Only edit `schema.sql`; the REST API is generated from the schema, so a column
  added here is reachable immediately.
