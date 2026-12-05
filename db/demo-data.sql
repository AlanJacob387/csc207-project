-- TEAM - presentation data for the hosted store (Supabase Postgres).
--
-- READ THIS BEFORE RUNNING IT.
--
-- This script OVERWRITES the following rows if they already exist:
--   * the accounts admin1, coach1-coach3, player1-player28 and parent1-parent4
--     (password, display name, role and active flag are reset; every password
--     becomes the plaintext value pw)
--   * the teams demo-team, north-team and south-team (name, sport, coach and
--     roster are reset)
--   * every family link that belongs to parent1-parent4
-- It DELETES and re-creates every event, announcement and notification whose id
-- starts with "demo-". Deleting a demo event also removes, through the foreign
-- keys, any attendance, RSVP, absence notice or notification someone added to
-- that event from the app.
--
-- It never deletes an account, and it does not touch any other team, event or
-- announcement. Run it against the shared database only when the team agrees
-- the demo accounts can be reset.
--
-- How to run: paste the whole file into the Supabase SQL Editor and press Run.
-- db/schema.sql must have been applied first. Running it again is safe and
-- gives the same data.
--
-- Every date is worked out from the day the script runs, in Toronto time,
-- because the app compares event times against the laptop's local clock. Run it
-- on the day of the presentation (or again that morning) so "past" and
-- "upcoming" line up with what the audience sees.
--
-- Date and time columns are text in the exact form LocalDateTime.toString()
-- writes when the seconds are zero, for example 2026-11-01T18:00, so
-- EntityJsonMapper reads every row back without an error.
--
-- Passwords are stored as plaintext pw. PasswordHasher still accepts plaintext,
-- and LoginInteractor only re-hashes a password that meets the 8 character
-- minimum, so pw stays as it is and the script stays re-runnable.

begin;

-- ---------------------------------------------------------------------------
-- Helpers. pg_temp objects disappear when the session ends.
-- ---------------------------------------------------------------------------

-- The text form LocalDateTime.toString() gives a time with zero seconds.
create or replace function pg_temp.ldt(ts timestamp) returns text
language sql immutable as $$
    select to_char(ts, 'YYYY-MM-DD"T"HH24:MI')
$$;

-- Today's date and the current time in Toronto. now() is fixed for the whole
-- transaction, so every statement below sees the same day.
create or replace function pg_temp.today() returns date
language sql stable as $$
    select (now() at time zone 'America/Toronto')::date
$$;

-- A timestamp a number of days from today at a given time of day.
create or replace function pg_temp.at_day(day_offset int, at_time time) returns timestamp
language sql stable as $$
    select (pg_temp.today() + day_offset) + at_time
$$;

-- Same result as Java's UUID.nameUUIDFromBytes(text.getBytes(UTF_8)): an MD5
-- hash with the version set to 3 and the IETF variant bits. The app builds
-- absence notice ids this way, so a parent who re-submits a seeded notice from
-- the app updates it instead of being refused as a duplicate.
create or replace function pg_temp.java_name_uuid(identity text) returns text
language sql immutable as $$
    select substr(h, 1, 8) || '-' || substr(h, 9, 4) || '-'
        || '3' || substr(h, 14, 3) || '-'
        || lpad(to_hex((('x' || substr(h, 17, 2))::bit(8)::int & 63) | 128), 2, '0')
        || substr(h, 19, 2) || '-' || substr(h, 21, 12)
    from (select md5(convert_to(identity, 'UTF8')) as h) as hashed
$$;

-- ---------------------------------------------------------------------------
-- Safety checks before anything is changed.
-- ---------------------------------------------------------------------------

create temp table demo_users (
    username     text primary key,
    display_name text not null,
    role         text not null,
    active       boolean not null
) on commit drop;

insert into demo_users (username, display_name, role, active) values
    ('admin1',   'Ada Fernandes',      'ADMIN',  true),
    ('coach1',   'Marcus Bell',        'COACH',  true),
    ('coach2',   'Sofia Marchetti',    'COACH',  true),
    ('coach3',   'Priya Raman',        'COACH',  true),
    -- Toronto Hawks
    ('player1',  'Kenji Nakamura',     'PLAYER', true),
    ('player2',  'Emi Nakamura',       'PLAYER', true),
    ('player3',  'Omar Haddad',        'PLAYER', true),
    ('player9',  'Jordan Clarke',      'PLAYER', true),
    ('player10', 'Ethan Wong',         'PLAYER', true),
    ('player11', 'Malik Robinson',     'PLAYER', true),
    ('player12', 'Noah Fitzgerald',    'PLAYER', true),
    ('player13', 'Arjun Mehta',        'PLAYER', true),
    ('player14', 'Liam O''Connor',     'PLAYER', true),
    -- Ottawa Bears
    ('player4',  'Layla Haddad',       'PLAYER', true),
    ('player5',  'Lucas Moreau',       'PLAYER', true),
    ('player6',  'Chloe Moreau',       'PLAYER', true),
    ('player15', 'Mateo Silva',        'PLAYER', true),
    ('player16', 'Hannah Kowalski',    'PLAYER', true),
    ('player17', 'Isaac Mensah',       'PLAYER', true),
    ('player18', 'Zoe Tremblay',       'PLAYER', true),
    ('player19', 'Ryan Gill',          'PLAYER', true),
    ('player20', 'Ava Lindgren',       'PLAYER', true),
    ('player21', 'Gabriel Santos',     'PLAYER', true),
    -- Hamilton Falcons
    ('player7',  'Tobi Adeyemi',       'PLAYER', true),
    ('player8',  'Funmi Adeyemi',      'PLAYER', true),
    ('player22', 'Maya Chen',          'PLAYER', true),
    ('player23', 'Sophie Laurent',     'PLAYER', true),
    ('player24', 'Nadia Rahman',       'PLAYER', true),
    ('player25', 'Isabella Rossi',     'PLAYER', true),
    ('player26', 'Hana Kim',           'PLAYER', true),
    ('player27', 'Claire Dubois',      'PLAYER', true),
    -- Left the club: deactivated and on no roster, so Manage Users has an
    -- inactive account to show and reactivate.
    ('player28', 'Ben Carter',         'PLAYER', false),
    -- Parents
    ('parent1',  'Grace Nakamura',     'PARENT', true),
    ('parent2',  'David Haddad',       'PARENT', true),
    ('parent3',  'Elena Moreau',       'PARENT', true),
    ('parent4',  'Samuel Adeyemi',     'PARENT', true);

create temp table demo_teams (
    team_id   text primary key,
    name      text not null,
    sport     text not null,
    coach     text not null,
    location  text not null,
    roster    text[] not null
) on commit drop;

-- Same ids, names, sports and venues as app/DemoDataSeeder.java. All three
-- venues were checked against the address service the weather page uses.
insert into demo_teams (team_id, name, sport, coach, location, roster) values
    ('demo-team',  'Toronto Hawks',    'Basketball', 'coach1',
     '55 Harbord Street, Toronto, ON',
     array['player1', 'player2', 'player3', 'player9', 'player10',
           'player11', 'player12', 'player13', 'player14']),
    ('north-team', 'Ottawa Bears',     'Soccer',     'coach2',
     '2020 Ogilvie Road, Ottawa, ON',
     array['player4', 'player5', 'player6', 'player15', 'player16',
           'player17', 'player18', 'player19', 'player20', 'player21']),
    ('south-team', 'Hamilton Falcons', 'Volleyball', 'coach3',
     '25 Hester Street, Hamilton, ON',
     array['player7', 'player8', 'player22', 'player23',
           'player24', 'player25', 'player26', 'player27']);

-- The schema treats usernames and team ids that differ only in capital letters
-- as the same, so an existing "Coach1" would make the upsert fail halfway with
-- a less helpful message. Stop here instead.
do $$
declare
    clash text;
begin
    select string_agg(u."username", ', ') into clash
    from public.users u
    join demo_users d on lower(u."username") = lower(d.username)
    where u."username" <> d.username;
    if clash is not null then
        raise exception 'Accounts clash with demo usernames (case only): %', clash;
    end if;

    select string_agg(t."teamId", ', ') into clash
    from public.teams t
    join demo_teams d on lower(t."teamId") = lower(d.team_id)
    where t."teamId" <> d.team_id;
    if clash is not null then
        raise exception 'Teams clash with demo team ids (case only): %', clash;
    end if;
end
$$;

-- ---------------------------------------------------------------------------
-- 1. Remove the previous run's demo rows, children first.
-- ---------------------------------------------------------------------------

delete from public.attendance          where "eventId" like 'demo-%';
delete from public.rsvps               where "eventId" like 'demo-%';
delete from public.absence_notices     where "eventId" like 'demo-%';
delete from public.event_notifications where "eventId" like 'demo-%'
                                          or "notificationId" like 'demo-%';
delete from public.announcements       where "announcementId" like 'demo-%';
delete from public.events              where "eventId" like 'demo-%';
delete from public.parent_links
    where "parentUsername" in ('parent1', 'parent2', 'parent3', 'parent4');

-- ---------------------------------------------------------------------------
-- 2. Accounts and teams (upsert, never delete).
-- ---------------------------------------------------------------------------

insert into public.users ("username", "password", "displayName", "role", "active")
select username, 'pw', display_name, role, active
from demo_users
on conflict ("username") do update set
    "password"    = excluded."password",
    "displayName" = excluded."displayName",
    "role"        = excluded."role",
    "active"      = excluded."active";

insert into public.teams ("teamId", "name", "sport", "coachUsername", "playerUsernames")
select team_id, name, sport, coach, roster
from demo_teams
on conflict ("teamId") do update set
    "name"            = excluded."name",
    "sport"           = excluded."sport",
    "coachUsername"   = excluded."coachUsername",
    "playerUsernames" = excluded."playerUsernames";

-- Same pairs as DemoDataSeeder: parent N is linked to players 2N-1 and 2N.
-- parent2 has one child on the Hawks and one on the Bears.
insert into public.parent_links ("parentUsername", "playerUsername") values
    ('parent1', 'player1'), ('parent1', 'player2'),
    ('parent2', 'player3'), ('parent2', 'player4'),
    ('parent3', 'player5'), ('parent3', 'player6'),
    ('parent4', 'player7'), ('parent4', 'player8');

-- ---------------------------------------------------------------------------
-- 3. Events, about three weeks back to three weeks ahead.
--
-- Ids follow DemoDataSeeder: demo-<teamId>-<day> for upcoming days, with
-- "past-" for earlier days. Notable rows:
--   demo-team-past-1     yesterday, no attendance yet (to record live)
--   demo-team-4          cancelled, upcoming
--   north-team-past-8    cancelled, in the past
--   demo-team-6-morning  and demo-team-6: two Hawks events on one day
--   north-team-15        last day inside the 16-day forecast window
--   demo-team-16 onward  past day 15, so the weather page shows the window edge
-- ---------------------------------------------------------------------------

create temp table demo_events (
    event_id   text primary key,
    team_id    text not null,
    type       text not null,
    day_offset int not null,
    at_time    time not null,
    opponent   text,
    cancelled  boolean not null default false
) on commit drop;

insert into demo_events (event_id, team_id, type, day_offset, at_time, opponent, cancelled) values
    -- Toronto Hawks: practices 18:00, games 19:30
    ('demo-demo-team-past-20',   'demo-team', 'PRACTICE', -20, '18:00', null, false),
    ('demo-demo-team-past-17',   'demo-team', 'GAME',     -17, '19:30', 'Scarborough Blaze', false),
    ('demo-demo-team-past-13',   'demo-team', 'PRACTICE', -13, '18:00', null, false),
    ('demo-demo-team-past-10',   'demo-team', 'GAME',     -10, '19:30', 'Mississauga Monarchs', false),
    ('demo-demo-team-past-6',    'demo-team', 'PRACTICE',  -6, '18:00', null, false),
    ('demo-demo-team-past-3',    'demo-team', 'GAME',      -3, '19:30', 'Etobicoke Eagles', false),
    ('demo-demo-team-past-1',    'demo-team', 'PRACTICE',  -1, '18:00', null, false),
    ('demo-demo-team-2',         'demo-team', 'PRACTICE',   2, '18:00', null, false),
    ('demo-demo-team-4',         'demo-team', 'PRACTICE',   4, '18:00', null, true),
    ('demo-demo-team-6-morning', 'demo-team', 'PRACTICE',   6, '10:00', null, false),
    ('demo-demo-team-6',         'demo-team', 'GAME',       6, '19:30', 'Brampton Thunder', false),
    ('demo-demo-team-9',         'demo-team', 'PRACTICE',   9, '18:00', null, false),
    ('demo-demo-team-13',        'demo-team', 'GAME',      13, '19:30', 'Markham Wolves', false),
    ('demo-demo-team-16',        'demo-team', 'PRACTICE',  16, '18:00', null, false),
    ('demo-demo-team-20',        'demo-team', 'GAME',      20, '19:30', 'Oakville Storm', false),
    -- Ottawa Bears: practices 18:30, games 14:00
    ('demo-north-team-past-21',  'north-team', 'PRACTICE', -21, '18:30', null, false),
    ('demo-north-team-past-18',  'north-team', 'GAME',     -18, '14:00', 'Gatineau United', false),
    ('demo-north-team-past-14',  'north-team', 'PRACTICE', -14, '18:30', null, false),
    ('demo-north-team-past-11',  'north-team', 'GAME',     -11, '14:00', 'Kanata Strikers', false),
    ('demo-north-team-past-8',   'north-team', 'GAME',      -8, '14:00', 'Nepean Hotspurs', true),
    ('demo-north-team-past-7',   'north-team', 'PRACTICE',  -7, '18:30', null, false),
    ('demo-north-team-past-4',   'north-team', 'PRACTICE',  -4, '18:30', null, false),
    ('demo-north-team-past-2',   'north-team', 'GAME',      -2, '14:00', 'Orleans Rovers', false),
    ('demo-north-team-1',        'north-team', 'PRACTICE',   1, '18:30', null, false),
    ('demo-north-team-3',        'north-team', 'GAME',       3, '14:00', 'Barrhaven Lions', false),
    ('demo-north-team-8',        'north-team', 'PRACTICE',   8, '18:30', null, false),
    ('demo-north-team-10',       'north-team', 'GAME',      10, '14:00', 'Gloucester Celtic', false),
    ('demo-north-team-15',       'north-team', 'PRACTICE',  15, '18:30', null, false),
    ('demo-north-team-18',       'north-team', 'GAME',      18, '14:00', 'Cumberland FC', false),
    -- Hamilton Falcons: practices 19:00, games 18:00 (the day 5 game was moved to 19:30)
    ('demo-south-team-past-19',  'south-team', 'PRACTICE', -19, '19:00', null, false),
    ('demo-south-team-past-15',  'south-team', 'GAME',     -15, '18:00', 'Burlington Spikers', false),
    ('demo-south-team-past-12',  'south-team', 'PRACTICE', -12, '19:00', null, false),
    ('demo-south-team-past-9',   'south-team', 'PRACTICE',  -9, '19:00', null, false),
    ('demo-south-team-past-5',   'south-team', 'GAME',      -5, '18:00', 'Stoney Creek Aces', false),
    ('demo-south-team-past-2',   'south-team', 'PRACTICE',  -2, '19:00', null, false),
    ('demo-south-team-2',        'south-team', 'PRACTICE',   2, '19:00', null, false),
    ('demo-south-team-5',        'south-team', 'GAME',       5, '19:30', 'Grimsby Blockers', false),
    ('demo-south-team-7',        'south-team', 'PRACTICE',   7, '19:00', null, false),
    ('demo-south-team-12',       'south-team', 'GAME',      12, '18:00', 'Ancaster Smash', false),
    ('demo-south-team-19',       'south-team', 'PRACTICE',  19, '19:00', null, false);

insert into public.events ("eventId", "teamId", "type", "dateTime", "location", "opponent", "cancelled")
select e.event_id, e.team_id, e.type,
       pg_temp.ldt(pg_temp.at_day(e.day_offset, e.at_time)),
       t.location, e.opponent, e.cancelled
from demo_events e
join demo_teams t on t.team_id = e.team_id;

-- ---------------------------------------------------------------------------
-- 4. Attendance on past events, and RSVPs on upcoming ones.
--
-- Each player has a fixed pattern, read left to right against the team's
-- events in date order:
--   attendance  P = present, A = absent, E = excused (past, not cancelled,
--               except yesterday's Hawks practice, left for a live demo)
--   rsvp        Y = yes, N = no, - = has not answered (upcoming, not cancelled)
-- Answers thin out further ahead, as they would in a real team.
-- ---------------------------------------------------------------------------

create temp table demo_patterns (
    username   text primary key,
    attendance text not null,
    rsvp       text not null
) on commit drop;

insert into demo_patterns (username, attendance, rsvp) values
    -- Toronto Hawks: 6 recorded past events, 7 upcoming
    ('player1',  'PPPPPPP', 'NYYY---'),
    ('player2',  'PPEPPPP', 'YYYYY--'),
    ('player3',  'PAPPAPP', 'Y-YY---'),
    ('player9',  'PPPPPAP', 'YYY----'),
    ('player10', 'APPAPAP', '-------'),
    ('player11', 'PPPPPPP', 'YYYYYY-'),
    ('player12', 'PEEPPPP', 'YNYY---'),
    ('player13', 'PPAPPPP', '-YY----'),
    ('player14', 'AAPPPAP', 'Y------'),
    -- Ottawa Bears: 7 recorded past events, 6 upcoming
    ('player4',  'PPPAPPP', 'YN----'),
    ('player5',  'PPPPPPP', 'YYYY--'),
    ('player6',  'PPPEPPP', 'YYN---'),
    ('player15', 'PPPPPPA', 'YY----'),
    ('player16', 'PAPPPEP', '-Y----'),
    ('player17', 'APAPPAP', '------'),
    ('player18', 'PPPPPPP', 'YYYYY-'),
    ('player19', 'PPAPAPP', 'Y-Y---'),
    ('player20', 'EPPPPPP', 'YY----'),
    ('player21', 'PPPPAPP', '-Y----'),
    -- Hamilton Falcons: 6 recorded past events, 5 upcoming
    ('player7',  'PPPPPP',  'YYY--'),
    ('player8',  'PPEPPP',  'YY---'),
    ('player22', 'PPPPAP',  'YYYY-'),
    ('player23', 'APPPPA',  '-----'),
    ('player24', 'PPPPPP',  'YNY--'),
    ('player25', 'PAAPPP',  'Y----'),
    ('player26', 'PPPEPP',  'YY---'),
    ('player27', 'PPPPPA',  '-Y---');

-- A few game stats. Only written when the player was marked present.
create temp table demo_stats (
    event_id text not null,
    username text not null,
    note     text not null,
    primary key (event_id, username)
) on commit drop;

insert into demo_stats (event_id, username, note) values
    ('demo-demo-team-past-17',  'player11', '18 pts, 7 reb'),
    ('demo-demo-team-past-17',  'player1',  '12 pts, 5 ast'),
    ('demo-demo-team-past-10',  'player9',  '15 pts, 4 stl'),
    ('demo-demo-team-past-10',  'player3',  '9 pts, 8 reb'),
    ('demo-demo-team-past-3',   'player11', '22 pts, 10 reb'),
    ('demo-demo-team-past-3',   'player2',  '8 pts, 6 ast'),
    ('demo-north-team-past-18', 'player15', '1 goal'),
    ('demo-north-team-past-18', 'player18', '1 goal, 1 assist'),
    ('demo-north-team-past-11', 'player5',  '2 goals'),
    ('demo-north-team-past-2',  'player21', '1 assist'),
    ('demo-north-team-past-2',  'player19', 'Clean sheet in goal'),
    ('demo-south-team-past-15', 'player7',  '11 kills'),
    ('demo-south-team-past-15', 'player22', '4 aces'),
    ('demo-south-team-past-5',  'player24', '9 kills, 3 blocks'),
    ('demo-south-team-past-5',  'player8',  '22 assists');

with recorded as (
    select e.event_id, e.team_id,
           row_number() over (partition by e.team_id
                              order by e.day_offset, e.at_time) as n
    from demo_events e
    where e.day_offset < 0
      and not e.cancelled
      and e.event_id <> 'demo-demo-team-past-1'
),
marks as (
    select r.event_id, p.username,
           case substr(p.attendance, r.n::int, 1)
               when 'P' then 'PRESENT'
               when 'A' then 'ABSENT'
               when 'E' then 'EXCUSED'
           end as status
    from recorded r
    join demo_teams t on t.team_id = r.team_id
    join demo_patterns p on p.username = any (t.roster)
)
insert into public.attendance ("eventId", "playerUsername", "status", "statsNotes")
select m.event_id, m.username, m.status,
       case when m.status = 'PRESENT' then s.note end
from marks m
left join demo_stats s on s.event_id = m.event_id and s.username = m.username;

with upcoming as (
    select e.event_id, e.team_id,
           row_number() over (partition by e.team_id
                              order by e.day_offset, e.at_time) as n
    from demo_events e
    where e.day_offset > 0
      and not e.cancelled
),
answers as (
    select u.event_id, p.username, substr(p.rsvp, u.n::int, 1) as answer
    from upcoming u
    join demo_teams t on t.team_id = u.team_id
    join demo_patterns p on p.username = any (t.roster)
)
insert into public.rsvps ("eventId", "playerUsername", "response")
select event_id, username, case answer when 'Y' then 'YES' else 'NO' end
from answers
where answer in ('Y', 'N');

-- ---------------------------------------------------------------------------
-- 5. Announcements. The first one per team keeps DemoDataSeeder's id and text.
-- ---------------------------------------------------------------------------

insert into public.announcements ("announcementId", "teamId", "authorUsername", "message", "createdAt") values
    ('demo-post-0', 'demo-team', 'coach1',
     'Welcome to the season. Check the schedule and bring water.',
     pg_temp.ldt(pg_temp.at_day(-22, '09:15'))),
    ('demo-post-0-2', 'demo-team', 'coach1',
     'Great effort against the Monarchs tonight. We will go over the game film at the start of the next practice.',
     pg_temp.ldt(pg_temp.at_day(-10, '21:40'))),
    ('demo-post-0-3', 'demo-team', 'coach1',
     'The practice on ' || to_char(pg_temp.at_day(4, '18:00'), 'FMDay, FMMonth FMDD')
         || ' is cancelled because the gym is booked for exams. The shootaround on game day is still on at 10:00.',
     pg_temp.ldt(pg_temp.at_day(-1, '16:45'))),
    ('demo-post-1', 'north-team', 'coach2',
     'Welcome to the season. Check the schedule and bring water.',
     pg_temp.ldt(pg_temp.at_day(-22, '10:00'))),
    ('demo-post-1-2', 'north-team', 'coach2',
     'Today''s game against Nepean is cancelled. The field is closed after the storm and there is no makeup date yet.',
     pg_temp.ldt(pg_temp.at_day(-8, '11:30'))),
    ('demo-post-1-3', 'north-team', 'coach2',
     'White kits for the Barrhaven game. Please arrive 45 minutes early for the warm-up.',
     pg_temp.ldt(pg_temp.at_day(-1, '19:00'))),
    ('demo-post-2', 'south-team', 'coach3',
     'Welcome to the season. Check the schedule and bring water.',
     pg_temp.ldt(pg_temp.at_day(-22, '10:30'))),
    ('demo-post-2-2', 'south-team', 'coach3',
     'Big win over Stoney Creek tonight. Thank you to all the parents who drove.',
     pg_temp.ldt(pg_temp.at_day(-5, '21:15'))),
    ('demo-post-2-3', 'south-team', 'coach3',
     'The Grimsby game now starts at 19:30 instead of 18:00. The calendar has the new time.',
     pg_temp.ldt(pg_temp.at_day(-2, '13:15')));

-- ---------------------------------------------------------------------------
-- 6. Event notifications, worded exactly like EventChangeNotifications:
--    "<team> <practice|game> <scheduled|updated|cancelled> for <dateTime> at <location>."
-- Every event gets a "scheduled" entry about twelve days before it (never
-- later than yesterday morning), and the two cancellations and the moved game
-- get a second entry.
-- ---------------------------------------------------------------------------

insert into public.event_notifications
    ("notificationId", "eventId", "teamId", "changeType", "message", "createdAt")
select 'demo-note-' || e.event_id || '-created', e.event_id, e.team_id, 'CREATED',
       t.name || ' ' || lower(e.type) || ' scheduled for '
           -- The Grimsby game was first scheduled at 18:00, then moved.
           || pg_temp.ldt(pg_temp.at_day(e.day_offset,
                  case when e.event_id = 'demo-south-team-5' then time '18:00' else e.at_time end))
           || ' at ' || t.location || '.',
       pg_temp.ldt(least(pg_temp.at_day(e.day_offset - 12, '09:00'),
                         pg_temp.at_day(-1, '09:00'))
                   + (case e.team_id when 'demo-team' then 0
                                     when 'north-team' then 5 else 10 end) * interval '1 minute')
from demo_events e
join demo_teams t on t.team_id = e.team_id;

insert into public.event_notifications
    ("notificationId", "eventId", "teamId", "changeType", "message", "createdAt")
select 'demo-note-' || e.event_id || '-' || lower(c.change_type), e.event_id, e.team_id, c.change_type,
       t.name || ' ' || lower(e.type) || ' ' || c.verb || ' for '
           || pg_temp.ldt(pg_temp.at_day(e.day_offset, e.at_time))
           || ' at ' || t.location || '.',
       pg_temp.ldt(pg_temp.at_day(c.day_offset, c.at_time))
from (values
        ('demo-demo-team-4',        'CANCELLED', 'cancelled', -1, time '16:40'),
        ('demo-north-team-past-8',  'CANCELLED', 'cancelled', -8, time '11:25'),
        ('demo-south-team-5',       'CHANGED',   'updated',   -2, time '13:10')
     ) as c (event_id, change_type, verb, day_offset, at_time)
join demo_events e on e.event_id = c.event_id
join demo_teams t on t.team_id = e.team_id;

-- ---------------------------------------------------------------------------
-- 7. Absence notices. The first is DemoDataSeeder's notice. Each one matches
-- the data around it: the upcoming ones line up with a "no" RSVP, and the
-- past ones with an "excused" mark.
-- ---------------------------------------------------------------------------

insert into public.absence_notices
    ("noticeId", "parentUsername", "playerUsername", "eventId", "reason", "submittedAt")
select pg_temp.java_name_uuid(length(n.parent) || ':' || n.parent
                              || length(n.player) || ':' || n.player || n.event_id),
       n.parent, n.player, n.event_id, n.reason,
       pg_temp.ldt(pg_temp.at_day(n.day_offset, n.at_time))
from (values
        ('parent1', 'player1', 'demo-demo-team-2',
         'Family appointment; please excuse this absence.', -1, time '20:15'),
        ('parent2', 'player4', 'demo-north-team-3',
         'Layla will be out of town for a family wedding.', -2, time '08:30'),
        ('parent3', 'player6', 'demo-north-team-8',
         'Chloe has a dentist appointment that afternoon.', -1, time '12:05'),
        ('parent1', 'player2', 'demo-demo-team-past-13',
         'Emi has her school band concert that evening.', -15, time '19:40'),
        ('parent4', 'player8', 'demo-south-team-past-12',
         'Funmi sprained her ankle and is resting until the doctor clears her.', -13, time '07:50')
     ) as n (parent, player, event_id, reason, day_offset, at_time);

-- ---------------------------------------------------------------------------
-- 8. Self-checks. Any failure raises an error, and the whole script is rolled
-- back, so a bad run leaves the database exactly as it was.
-- ---------------------------------------------------------------------------

do $$
declare
    problem text;
begin
    -- create_event's rule (AppDataStore.hasActiveEvent): one active event per
    -- team, type and start time. Checked across every event of the demo teams,
    -- including any a teammate created from the app.
    -- Compared as timestamps, so 18:00 and 18:00:00 count as the same time.
    select string_agg(format('%s %s %s', "teamId", "type", slot), '; ') into problem
    from (
        select "teamId", "type", "dateTime"::timestamp as slot
        from public.events
        where not "cancelled"
          and "teamId" in (select team_id from demo_teams)
        group by "teamId", "type", "dateTime"::timestamp
        having count(*) > 1
    ) as dupes;
    if problem is not null then
        raise exception 'Two active events share a team, type and time: %', problem;
    end if;

    -- Every date column must read back with LocalDateTime.parse.
    if exists (select 1 from public.events
               where "eventId" like 'demo-%'
                 and "dateTime" !~ '^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$') then
        raise exception 'An event date is not in LocalDateTime.toString() form.';
    end if;

    -- Every rostered player has an account, and every team has its coach.
    select string_agg(r.player, ', ') into problem
    from demo_teams t, unnest(t.roster) as r (player)
    where not exists (select 1 from public.users u
                      where u."username" = r.player and u."role" = 'PLAYER');
    if problem is not null then
        raise exception 'Roster names without a player account: %', problem;
    end if;
    select string_agg(t.team_id, ', ') into problem
    from demo_teams t
    where not exists (select 1 from public.users u
                      where u."username" = t.coach and u."role" = 'COACH');
    if problem is not null then
        raise exception 'Teams whose coach is not a coach account: %', problem;
    end if;

    -- Attendance only on past, active demo events; RSVPs only on upcoming ones.
    if exists (select 1 from public.attendance a
               join demo_events e on e.event_id = a."eventId"
               where e.day_offset >= 0 or e.cancelled) then
        raise exception 'Attendance was written for an upcoming or cancelled event.';
    end if;
    if exists (select 1 from public.rsvps r
               join demo_events e on e.event_id = r."eventId"
               where e.day_offset <= 0 or e.cancelled) then
        raise exception 'An RSVP was written for a past or cancelled event.';
    end if;
end
$$;

commit;

-- Quick look after running (optional):
--   select "teamId", count(*) from public.events where "eventId" like 'demo-%' group by 1;
--   select "status", count(*) from public.attendance where "eventId" like 'demo-%' group by 1;
--   select "response", count(*) from public.rsvps where "eventId" like 'demo-%' group by 1;
