-- 삭제한 판매글은 행을 지우지 않고 삭제한 시각을 기록해 숨긴다. 채팅과 거래 기록이 판매글을 참조하기 때문이다(BE-16).
ALTER TABLE sale_post ADD COLUMN deleted_at datetime(6);
