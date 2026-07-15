-- Seed data: 10 teams, 2-3 players each (25 players in total).
-- GET /teams  -> 1 SELECT (teams)   + 10 SELECT (one per lazy players collection) = 11 SELECT
-- GET /players-> 1 SELECT (players) + 10 SELECT (one per distinct lazy team)      = 11 SELECT

INSERT INTO team (id, name) VALUES (1, 'FC Barcelona');
INSERT INTO team (id, name) VALUES (2, 'Real Madrid');
INSERT INTO team (id, name) VALUES (3, 'Manchester United');
INSERT INTO team (id, name) VALUES (4, 'Bayern Munich');
INSERT INTO team (id, name) VALUES (5, 'Juventus Turin');
INSERT INTO team (id, name) VALUES (6, 'Paris Saint-Germain');
INSERT INTO team (id, name) VALUES (7, 'Liverpool FC');
INSERT INTO team (id, name) VALUES (8, 'AC Milan');
INSERT INTO team (id, name) VALUES (9, 'Ajax Amsterdam');
INSERT INTO team (id, name) VALUES (10, 'Borussia Dortmund');

INSERT INTO player (id, name, team_id) VALUES (1,  'Marc Sole',        1);
INSERT INTO player (id, name, team_id) VALUES (2,  'Pau Ferrer',       1);
INSERT INTO player (id, name, team_id) VALUES (3,  'Jordi Camps',      1);
INSERT INTO player (id, name, team_id) VALUES (4,  'Diego Alonso',     2);
INSERT INTO player (id, name, team_id) VALUES (5,  'Sergio Vidal',     2);
INSERT INTO player (id, name, team_id) VALUES (6,  'Harry Boyle',      3);
INSERT INTO player (id, name, team_id) VALUES (7,  'Owen Whitfield',   3);
INSERT INTO player (id, name, team_id) VALUES (8,  'Callum Reed',      3);
INSERT INTO player (id, name, team_id) VALUES (9,  'Lukas Brandt',     4);
INSERT INTO player (id, name, team_id) VALUES (10, 'Jonas Keller',     4);
INSERT INTO player (id, name, team_id) VALUES (11, 'Matteo Ricci',     5);
INSERT INTO player (id, name, team_id) VALUES (12, 'Luca Fontana',     5);
INSERT INTO player (id, name, team_id) VALUES (13, 'Alessandro Greco', 5);
INSERT INTO player (id, name, team_id) VALUES (14, 'Hugo Lemaire',     6);
INSERT INTO player (id, name, team_id) VALUES (15, 'Antoine Roche',    6);
INSERT INTO player (id, name, team_id) VALUES (16, 'James Sutton',     7);
INSERT INTO player (id, name, team_id) VALUES (17, 'Daniel Frost',     7);
INSERT INTO player (id, name, team_id) VALUES (18, 'Liam Barker',      7);
INSERT INTO player (id, name, team_id) VALUES (19, 'Fabio Moretti',    8);
INSERT INTO player (id, name, team_id) VALUES (20, 'Enzo Colombo',     8);
INSERT INTO player (id, name, team_id) VALUES (21, 'Daan Visser',      9);
INSERT INTO player (id, name, team_id) VALUES (22, 'Sven de Jong',     9);
INSERT INTO player (id, name, team_id) VALUES (23, 'Niklas Weber',     10);
INSERT INTO player (id, name, team_id) VALUES (24, 'Felix Hartmann',   10);
INSERT INTO player (id, name, team_id) VALUES (25, 'Moritz Lang',      10);
