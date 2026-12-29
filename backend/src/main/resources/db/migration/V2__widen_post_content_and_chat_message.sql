-- tinytext는 255바이트(한글 85자)까지만 저장한다. 판매글 본문의 입력 제한 5,000자를 담도록 늘린다(BE-15).
ALTER TABLE sale_post MODIFY post_content text NOT NULL;
ALTER TABLE chat_message MODIFY message text NOT NULL;
