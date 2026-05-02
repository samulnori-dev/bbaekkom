CREATE TABLE `face_styles` (
  `face_style_id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `personality_id` bigint unsigned NOT NULL,
  `style_code` varchar(50) NOT NULL,
  PRIMARY KEY (`face_style_id`),
  UNIQUE KEY `uk_face_styles_style_code` (`style_code`),
  KEY `fk_face_styles_to_personalities_idx` (`personality_id`),
  CONSTRAINT `fk_face_styles_to_personalities`
    FOREIGN KEY (`personality_id`)
    REFERENCES `personalities` (`personality_id`)
    ON DELETE RESTRICT
    ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO `face_styles` (`personality_id`, `style_code`)
SELECT p.`personality_id`, CONCAT('personality_', p.`personality_id`, '_default')
FROM `personalities` p;

ALTER TABLE `faces`
  ADD COLUMN `face_style_id` bigint unsigned NULL AFTER `face_id`,
  ADD COLUMN `part_metadata` json NULL AFTER `mouth_url`;

DELETE FROM `faces`
WHERE `personality_id` IS NULL;

UPDATE `faces` f
JOIN `face_styles` fs ON fs.`personality_id` = f.`personality_id`
SET f.`face_style_id` = fs.`face_style_id`,
    f.`part_metadata` = JSON_OBJECT(
      'leftEye', JSON_OBJECT(),
      'rightEye', JSON_OBJECT(),
      'nose', JSON_OBJECT(),
      'mouth', JSON_OBJECT()
    );

ALTER TABLE `faces`
  MODIFY COLUMN `face_style_id` bigint unsigned NOT NULL,
  MODIFY COLUMN `part_metadata` json NOT NULL,
  ADD KEY `fk_faces_to_face_styles_idx` (`face_style_id`),
  ADD UNIQUE KEY `uk_faces_style_emotion` (`face_style_id`, `emotion`),
  ADD CONSTRAINT `fk_faces_to_face_styles`
    FOREIGN KEY (`face_style_id`)
    REFERENCES `face_styles` (`face_style_id`)
    ON DELETE CASCADE
    ON UPDATE CASCADE;

ALTER TABLE `characters`
  ADD COLUMN `face_style_id` bigint unsigned NULL AFTER `profile_id`,
  ADD COLUMN `thumbnail_image_url` varchar(2048) NULL AFTER `character_image_url`;

UPDATE `characters` c
JOIN `face_styles` fs ON fs.`personality_id` = c.`personality_id`
SET c.`face_style_id` = fs.`face_style_id`,
    c.`thumbnail_image_url` = c.`character_image_url`;

ALTER TABLE `characters`
  MODIFY COLUMN `face_style_id` bigint unsigned NOT NULL,
  MODIFY COLUMN `thumbnail_image_url` varchar(2048) NOT NULL,
  ADD KEY `fk_characters_to_face_styles_idx` (`face_style_id`),
  ADD CONSTRAINT `fk_characters_to_face_styles`
    FOREIGN KEY (`face_style_id`)
    REFERENCES `face_styles` (`face_style_id`)
    ON DELETE RESTRICT
    ON UPDATE CASCADE;

ALTER TABLE `characters`
  DROP FOREIGN KEY `fk_characters_to_personalities`;

ALTER TABLE `characters`
  DROP INDEX `fk_characters_to_personalities_idx`,
  DROP COLUMN `personality_id`;

ALTER TABLE `faces`
  DROP FOREIGN KEY `fk_faces_to_personalities`;

ALTER TABLE `faces`
  DROP INDEX `fk_faces_to_personalities_idx`,
  DROP COLUMN `personality_id`;
