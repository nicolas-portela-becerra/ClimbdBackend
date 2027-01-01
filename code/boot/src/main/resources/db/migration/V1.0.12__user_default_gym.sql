-- The gym whose walls the app opens on. Gyms are deleted logically, so deleting one clears it in code.
ALTER TABLE "user" ADD COLUMN default_gym_id INT NULL REFERENCES gym(id);
