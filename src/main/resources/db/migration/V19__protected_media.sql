-- V19: memory photos, videos and voice notes stop being public files.
--
-- delivery (Cloudinary's "type" for the file):
--   upload         public: anyone with the address can open it (every file before V19)
--   authenticated  Cloudinary only serves it at an address signed with our API secret
--
-- The app never sees a Cloudinary address any more: it gets our own short-lived links
-- (/api/v1/media/{id}/...), which check their signature and expiry, then redirect.
-- MediaProtectJob moves the older public files to "authenticated" a few at a time.
ALTER TABLE memory_media
    ADD COLUMN delivery VARCHAR(16) NOT NULL DEFAULT 'upload'
        CHECK (delivery IN ('upload', 'authenticated'));

-- The background job looks for files still public; a partial index keeps that small.
CREATE INDEX idx_memory_media_public ON memory_media (public_id) WHERE delivery = 'upload';
