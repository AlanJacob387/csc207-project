# Demo data for the hosted store

`db/demo-data.sql` fills the shared Supabase database with a season's worth of
data for the presentation. This page lists what it creates, so whoever is
presenting can drive the app without reading SQL.

**Every account's password is `pw`.**

## Before you run it

- It **resets** the accounts listed below and the teams `demo-team`,
  `north-team` and `south-team`, if they already exist. A changed password,
  display name or roster on any of them goes back to what is listed here.
- It deletes and re-creates every event, announcement and notification whose id
  starts with `demo-`. Anything someone added to a demo event from the app
  (an RSVP, attendance, an absence notice) goes with it.
- It never deletes an account, and it leaves every other team and event alone.
- Dates are worked out from the day it runs, so run it on the day of the
  presentation.

## How to run it

1. Open the Supabase project, then **SQL Editor**, then **New query**.
2. Paste the whole of `db/demo-data.sql` and press **Run**.
3. It should finish with "Success. No rows returned". If it stops with an
   error, nothing was changed; the message says what clashed.
4. Start the app (it must already point at the hosted database) and sign in.

## Accounts

| Username | Name | Role | Team(s) |
|---|---|---|---|
| `admin1` | Ada Fernandes | Admin | sees every team |
| `coach1` | Marcus Bell | Coach | Toronto Hawks |
| `coach2` | Sofia Marchetti | Coach | Ottawa Bears |
| `coach3` | Priya Raman | Coach | Hamilton Falcons |
| `player1` | Kenji Nakamura | Player | Toronto Hawks |
| `parent1` | Grace Nakamura | Parent | children `player1`, `player2` (Hawks) |
| `parent2` | David Haddad | Parent | children `player3` (Hawks), `player4` (Bears) |
| `parent3` | Elena Moreau | Parent | children `player5`, `player6` (Bears) |
| `parent4` | Samuel Adeyemi | Parent | children `player7`, `player8` (Falcons) |

The quickest tour uses one account per role: `admin1`, `coach1`, `player1`,
`parent1`.

### Teams and rosters

| Team | Id | Sport | Coach | Venue |
|---|---|---|---|---|
| Toronto Hawks | `demo-team` | Basketball | `coach1` | 55 Harbord Street, Toronto, ON |
| Ottawa Bears | `north-team` | Soccer | `coach2` | 2020 Ogilvie Road, Ottawa, ON |
| Hamilton Falcons | `south-team` | Volleyball | `coach3` | 25 Hester Street, Hamilton, ON |

- **Toronto Hawks (9):** player1 Kenji Nakamura, player2 Emi Nakamura,
  player3 Omar Haddad, player9 Jordan Clarke, player10 Ethan Wong,
  player11 Malik Robinson, player12 Noah Fitzgerald, player13 Arjun Mehta,
  player14 Liam O'Connor
- **Ottawa Bears (10):** player4 Layla Haddad, player5 Lucas Moreau,
  player6 Chloe Moreau, player15 Mateo Silva, player16 Hannah Kowalski,
  player17 Isaac Mensah, player18 Zoe Tremblay, player19 Ryan Gill,
  player20 Ava Lindgren, player21 Gabriel Santos
- **Hamilton Falcons (8):** player7 Tobi Adeyemi, player8 Funmi Adeyemi,
  player22 Maya Chen, player23 Sophie Laurent, player24 Nadia Rahman,
  player25 Isabella Rossi, player26 Hana Kim, player27 Claire Dubois

`player28` (Ben Carter) is deactivated and on no team, so Manage Users has an
account to reactivate.

## What is in the schedule

Days are counted from the day the script ran.

- About three weeks of past events per team, each with attendance recorded,
  except **yesterday's Hawks practice**, which is left blank so attendance can
  be recorded live as `coach1`.
- About three weeks of upcoming events with RSVPs. Several players have not
  answered, so the coach's list of non-responders is never empty.
- Two cancelled events: a Hawks practice four days ahead and a Bears game eight
  days ago.
- Two Hawks events six days ahead: a 10:00 shootaround and a 19:30 game.
- The Falcons game five days ahead was moved from 18:00 to 19:30, which shows as
  an "updated" notification.
- Events 16 or more days ahead are outside the forecast window, so the Weather
  page shows where forecasts stop. The Bears practice 15 days ahead is the last
  one with a forecast.

## Things worth showing

- **Uniqueness rule:** as `coach1`, try to create a Hawks practice at the same
  date and time as the one two days ahead. It is refused with "This team
  already has a practice at ...". The cancelled practice's slot (four days
  ahead) is accepted.
- **Absence notice:** as `parent1`, Kenji already has a notice for the Hawks
  practice two days ahead. Submitting again updates the reason instead of
  making a second notice.
- **Two children on two teams:** `parent2` sees both the Hawks and the Bears.
- **Changing a password:** works from Account, but the new password must be at
  least 8 characters. That account then no longer uses `pw` until the script is
  run again.
