-- Reset hacker (user_id = 2) stats to default
UPDATE users 
SET currency = 1600, level = 1, xp = 0 
WHERE id = 2;

-- Remove hacker's collection
DELETE FROM user_collection 
WHERE user_id = 2;

-- Remove hacker's pull history
DELETE FROM pull_history 
WHERE user_id = 2;

-- Clear the global leaderboard
TRUNCATE TABLE game_scores;
