# TEAM — final product specification

## Purpose and minimum viable product

TEAM (Team Events and Athlete Management) brings a sports team's schedule, attendance, player progress, roster and communications into one shared workspace. It replaces scattered messages, spreadsheets and paper attendance sheets. Coaches, players, parents and administrators have different responsibilities and see the information relevant to their role. The application retains saved information between sessions, and a team using the shared store can see updates from different devices.

## User stories and observable behaviour

| User | Goal | Observable outcome |
|---|---|---|
| Coach | Schedule practices and games | Create an event for an assigned team, inspect the calendar and event list, edit or cancel an event, and export the schedule. |
| Coach | Track attendance and development | Open a started, non-cancelled event, mark each player's attendance, add performance notes and correct existing records. |
| Player | Plan upcoming commitments | See scheduled team events, answer Yes or No to an upcoming event, and change the answer before it starts. Coaches can see the team's responses, including unanswered entries. |
| Player | Review personal progress | See personal attendance history, attendance counts, rate and coach notes for started, non-cancelled events. |
| Parent | Stay informed about the team | Read authorized announcements and event-change notices for linked children. |
| Parent | Follow a child's schedule | View linked children's team events and submit or update a reason for an upcoming absence; the assigned coach can read it. |
| Administrator | Organize teams and families | Create teams, assign active coaches, add and remove players, and approve relationships between active parent/player accounts and remove existing relationships. |
| Administrator | Manage accounts | Create accounts, change roles, deactivate and reactivate accounts. Users can sign in, sign out and change their own password. |

## Supporting functionality

- Team announcements can be published by authorized coaches and read by relevant users.
- Coaches can look up a weather forecast by venue street address and date, check weather for an event, and flag upcoming events when forecast precipitation probability reaches 60%.
- Information that cannot be loaded or saved should produce a clear error instead of silently appearing successful.
- Access is checked by the application according to roles and team relationships. The shared demonstration environment is for fictitious data only.

## Deliberate scope boundaries

The delivered performance tracking uses attendance totals and free-text coach notes, not separate structured per-sport statistics. Parents are linked to players by administrators rather than through an invitation flow. Weather is a forecast, not an automatic cancellation decision. Simultaneous edits and production-grade database authorization remain documented limitations.
