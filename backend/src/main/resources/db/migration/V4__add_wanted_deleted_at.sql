-- 삭제한 구해요 글은 행을 지우지 않고 삭제한 시각을 기록해 숨긴다. 신고가 구해요 글을 참조하기 때문이다(BE-17).
ALTER TABLE wanted ADD COLUMN deleted_at datetime(6);
