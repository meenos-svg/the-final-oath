-- Part 146: alliance chat lines remember the sender's Decorate frame and chat bubble, like kingdom chat
--   (part 142 / 143), so frames and bubbles such as Bullishness show in Alliance chat too.

ALTER TABLE alliance_messages ADD COLUMN IF NOT EXISTS sender_frame text;
ALTER TABLE alliance_messages ADD COLUMN IF NOT EXISTS sender_bubble text;

CREATE OR REPLACE FUNCTION cf_alliance_chat_mute() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE m player_mutes; p players;
BEGIN
  IF NEW.sender_id IS NOT NULL AND coalesce(NEW.message_type, 'CHAT') = 'CHAT' THEN
    SELECT * INTO m FROM player_mutes WHERE player_id = NEW.sender_id AND until > now();
    IF FOUND THEN
      RAISE EXCEPTION 'You are muted in chat until % UTC.', to_char(m.until AT TIME ZONE 'utc', 'Mon DD HH24:MI');
    END IF;
  END IF;
  IF NEW.sender_id IS NOT NULL THEN   -- part 146: the sender's look
    SELECT * INTO p FROM players WHERE id = NEW.sender_id;
    IF FOUND THEN
      NEW.sender_frame := coalesce(NEW.sender_frame, p.frame);
      IF NEW.sender_bubble IS NULL AND p.decor_equipped ? 'BUBBLE' AND cf_decor_has(p.id, p.decor_equipped ->> 'BUBBLE') THEN
        NEW.sender_bubble := p.decor_equipped ->> 'BUBBLE';
      END IF;
    END IF;
  END IF;
  RETURN NEW;
END $$;
