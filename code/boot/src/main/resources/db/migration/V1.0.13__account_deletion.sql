ALTER TABLE ascent DROP CONSTRAINT ascent_user_id_fkey,
    ADD CONSTRAINT ascent_user_id_fkey FOREIGN KEY (user_id) REFERENCES "user"(id) ON DELETE CASCADE;
ALTER TABLE competition_participant DROP CONSTRAINT competition_participant_user_id_fkey,
    ADD CONSTRAINT competition_participant_user_id_fkey
        FOREIGN KEY (user_id) REFERENCES "user"(id) ON DELETE CASCADE;
ALTER TABLE competition_result DROP CONSTRAINT competition_result_participant_id_competition_id_fkey,
    ADD CONSTRAINT competition_result_participant_id_competition_id_fkey
        FOREIGN KEY (participant_id, competition_id)
        REFERENCES competition_participant (id, competition_id) ON DELETE CASCADE;
ALTER TABLE gym_staff DROP CONSTRAINT gym_owner_user_id_fkey,
    ADD CONSTRAINT gym_owner_user_id_fkey FOREIGN KEY (user_id) REFERENCES "user"(id) ON DELETE CASCADE;

INSERT INTO "user" (id, email, name, role, provider, created_date, active)
VALUES (0, 'deleted@climbd.invalid', 'Deleted user', 'USER', 'SYSTEM', now(), TRUE);

ALTER TABLE boulder ALTER COLUMN creator_id SET DEFAULT 0,
    DROP CONSTRAINT boulder_creator_id_fkey,
    ADD CONSTRAINT boulder_creator_id_fkey
        FOREIGN KEY (creator_id) REFERENCES "user"(id) ON DELETE SET DEFAULT;
ALTER TABLE gym ALTER COLUMN creator_id SET DEFAULT 0,
    DROP CONSTRAINT gym_creator_id_fkey,
    ADD CONSTRAINT gym_creator_id_fkey
        FOREIGN KEY (creator_id) REFERENCES "user"(id) ON DELETE SET DEFAULT;
ALTER TABLE gym_staff ALTER COLUMN assigned_by SET DEFAULT 0,
    DROP CONSTRAINT gym_owner_assigned_by_fkey,
    ADD CONSTRAINT gym_owner_assigned_by_fkey
        FOREIGN KEY (assigned_by) REFERENCES "user"(id) ON DELETE SET DEFAULT;
ALTER TABLE wall_image ALTER COLUMN uploaded_by SET DEFAULT 0,
    DROP CONSTRAINT wall_image_uploaded_by_fkey,
    ADD CONSTRAINT wall_image_uploaded_by_fkey
        FOREIGN KEY (uploaded_by) REFERENCES "user"(id) ON DELETE SET DEFAULT;
ALTER TABLE wall_hold ALTER COLUMN created_by SET DEFAULT 0,
    DROP CONSTRAINT wall_hold_created_by_fkey,
    ADD CONSTRAINT wall_hold_created_by_fkey
        FOREIGN KEY (created_by) REFERENCES "user"(id) ON DELETE SET DEFAULT;
