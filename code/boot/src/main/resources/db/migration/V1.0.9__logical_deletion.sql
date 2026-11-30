-- Logical deletion: deletes set is_deleted instead of removing the row, and the app only reads
-- rows where it is false. competition_ranking (history) and "user" (uses active) never delete.
ALTER TABLE gym                     ADD COLUMN is_deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE gym_staff               ADD COLUMN is_deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE wall_image              ADD COLUMN is_deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE wall_hold               ADD COLUMN is_deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE boulder                 ADD COLUMN is_deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE "hold"                  ADD COLUMN is_deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE competition             ADD COLUMN is_deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE competition_participant ADD COLUMN is_deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE competition_result      ADD COLUMN is_deleted BOOLEAN NOT NULL DEFAULT FALSE;

-- Deleted rows must not block adding the same staff member or registering the same user again.
-- gym_staff keeps the constraint name it had as gym_owner.
ALTER TABLE gym_staff DROP CONSTRAINT gym_owner_user_id_gym_id_key;
CREATE UNIQUE INDEX uq_gym_staff_user_gym ON gym_staff (user_id, gym_id) WHERE NOT is_deleted;

ALTER TABLE competition_participant DROP CONSTRAINT competition_participant_competition_id_user_id_key;
CREATE UNIQUE INDEX uq_competition_participant_comp_user
    ON competition_participant (competition_id, user_id) WHERE NOT is_deleted;

-- Historify sets boulder.competition_id to NULL after deleting the results. Deleted results now
-- stay, so they can't be tied to the boulder's competition_id any more. upsertResults still only
-- writes results for boulders of the competition.
ALTER TABLE competition_result DROP CONSTRAINT competition_result_boulder_id_competition_id_fkey,
    ADD CONSTRAINT competition_result_boulder_id_fkey FOREIGN KEY (boulder_id) REFERENCES boulder (id);
