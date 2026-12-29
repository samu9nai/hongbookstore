-- 첫 스키마. ddl-auto: update가 MySQL 8.4에 만들던 구조를 그대로 옮겼다(OPS-01).
-- 자동으로 붙던 제약 이름만 읽을 수 있는 이름으로 바꿨다. 외래키 인덱스는 MySQL이 외래키와 같은 이름으로 만든다.

CREATE TABLE book (
    book_id bigint NOT NULL AUTO_INCREMENT,
    author varchar(255) NOT NULL,
    created_at datetime(6) NOT NULL,
    is_custom bit(1) NOT NULL,
    isbn varchar(13),
    original_price int,
    publisher varchar(255) NOT NULL,
    title varchar(255) NOT NULL,
    updated_at datetime(6) NOT NULL,
    PRIMARY KEY (book_id),
    UNIQUE KEY uk_book_isbn (isbn)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE category (
    category_id bigint NOT NULL AUTO_INCREMENT,
    created_at datetime(6) NOT NULL,
    name varchar(100) NOT NULL,
    updated_at datetime(6) NOT NULL,
    parent_id bigint,
    PRIMARY KEY (category_id),
    CONSTRAINT fk_category_parent_id FOREIGN KEY (parent_id) REFERENCES category (category_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE deactivated_users (
    id bigint NOT NULL AUTO_INCREMENT,
    deactivated_at datetime(6) NOT NULL,
    reason varchar(255),
    user_id bigint NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_deactivated_user_user_id (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE place_reviews (
    review_id bigint NOT NULL AUTO_INCREMENT,
    content text NOT NULL,
    created_at datetime(6) NOT NULL,
    dislikes_count int NOT NULL,
    likes_count int NOT NULL,
    place_id bigint NOT NULL,
    rating int NOT NULL,
    updated_at datetime(6) NOT NULL,
    user_id bigint NOT NULL,
    username varchar(100) NOT NULL,
    PRIMARY KEY (review_id),
    UNIQUE KEY uk_place_user (place_id, user_id),
    KEY idx_place_reviews_place_id (place_id),
    KEY idx_place_reviews_place_created (place_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE places (
    place_id bigint NOT NULL AUTO_INCREMENT,
    address varchar(512) NOT NULL,
    category varchar(255),
    description varchar(1000),
    lat double NOT NULL,
    lng double NOT NULL,
    name varchar(255) NOT NULL,
    PRIMARY KEY (place_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE user_categories (
    id bigint NOT NULL AUTO_INCREMENT,
    created_at datetime(6) NOT NULL,
    name varchar(80) NOT NULL,
    updated_at datetime(6) NOT NULL,
    user_id bigint NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_user_category_name_per_user (user_id, name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE users (
    id bigint NOT NULL AUTO_INCREMENT,
    created_at datetime(6) NOT NULL,
    email varchar(100) NOT NULL,
    email_verification_token varchar(255),
    email_verification_token_expires_at datetime(6),
    profile_image_path varchar(255),
    role enum('ADMIN', 'STUDENT', 'USER') NOT NULL,
    student_verified bit(1) NOT NULL,
    univ_email varchar(255),
    updated_at datetime(6) NOT NULL,
    username varchar(25) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_email (email),
    UNIQUE KEY uk_users_username (username),
    UNIQUE KEY uk_users_univ_email (univ_email)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE wanted_comment (
    id bigint NOT NULL AUTO_INCREMENT,
    author_nickname varchar(255) NOT NULL,
    content text NOT NULL,
    content_toxic bit(1) NOT NULL,
    content_toxic_clean double,
    content_toxic_level varchar(255),
    content_toxic_malicious double,
    content_toxic_reason varchar(255),
    created_at datetime(6) NOT NULL,
    deleted bit(1) NOT NULL,
    depth int NOT NULL,
    nickname varchar(255),
    parent_id bigint,
    updated_at datetime(6) NOT NULL,
    user_id bigint NOT NULL,
    wanted_id bigint NOT NULL,
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE book_category (
    book_category_id bigint NOT NULL AUTO_INCREMENT,
    created_at datetime(6) NOT NULL,
    updated_at datetime(6) NOT NULL,
    book_id bigint NOT NULL,
    category_id bigint NOT NULL,
    PRIMARY KEY (book_category_id),
    CONSTRAINT fk_book_category_category_id FOREIGN KEY (category_id) REFERENCES category (category_id),
    CONSTRAINT fk_book_category_book_id FOREIGN KEY (book_id) REFERENCES book (book_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE my_locations (
    id bigint NOT NULL AUTO_INCREMENT,
    address varchar(255) NOT NULL,
    created_at datetime(6) NOT NULL,
    is_default bit(1) NOT NULL,
    latitude double,
    longitude double,
    name varchar(100) NOT NULL,
    updated_at datetime(6) NOT NULL,
    user_id bigint NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_my_locations_user_id FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE review_photos (
    review_photo_id bigint NOT NULL AUTO_INCREMENT,
    created_at datetime(6) NOT NULL,
    sort_order int NOT NULL,
    url varchar(500) NOT NULL,
    review_id bigint NOT NULL,
    PRIMARY KEY (review_photo_id),
    CONSTRAINT fk_review_photos_review_id FOREIGN KEY (review_id) REFERENCES place_reviews (review_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE review_reactions (
    review_reaction_id bigint NOT NULL AUTO_INCREMENT,
    created_at datetime(6) NOT NULL,
    reaction enum('DISLIKE', 'LIKE') NOT NULL,
    user_id bigint NOT NULL,
    review_id bigint NOT NULL,
    PRIMARY KEY (review_reaction_id),
    UNIQUE KEY uq_review_user (review_id, user_id),
    CONSTRAINT fk_review_reactions_review_id FOREIGN KEY (review_id) REFERENCES place_reviews (review_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE sale_post (
    post_id bigint NOT NULL AUTO_INCREMENT,
    content_toxic bit(1) NOT NULL,
    content_toxic_clean double,
    content_toxic_level varchar(255),
    content_toxic_malicious double,
    content_toxic_reason varchar(255),
    created_at datetime(6) NOT NULL,
    detail_category varchar(100),
    latitude decimal(10,8),
    location_name varchar(255),
    longitude decimal(11,8),
    main_category varchar(20),
    negotiable bit(1) NOT NULL,
    offcampus_station_code varchar(64) NOT NULL,
    oncampus_place_code varchar(64) NOT NULL,
    post_content tinytext NOT NULL,
    post_title varchar(255) NOT NULL,
    price int NOT NULL,
    status enum('FOR_SALE', 'RESERVED', 'SOLD_OUT') NOT NULL,
    sub_category varchar(50),
    tear_condition enum('HIGH', 'LOW', 'MEDIUM') NOT NULL,
    updated_at datetime(6) NOT NULL,
    views int NOT NULL DEFAULT 0,
    water_condition enum('HIGH', 'LOW', 'MEDIUM') NOT NULL,
    writing_condition enum('HIGH', 'LOW', 'MEDIUM') NOT NULL,
    book_id bigint NOT NULL,
    buyer_id bigint,
    seller_id bigint NOT NULL,
    PRIMARY KEY (post_id),
    CONSTRAINT fk_sale_post_seller_id FOREIGN KEY (seller_id) REFERENCES users (id),
    CONSTRAINT fk_sale_post_buyer_id FOREIGN KEY (buyer_id) REFERENCES users (id),
    CONSTRAINT fk_sale_post_book_id FOREIGN KEY (book_id) REFERENCES book (book_id),
    CONSTRAINT chk_sale_post_price CHECK (price >= 0 AND price <= 1000000000)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE user_category_places (
    place_id bigint NOT NULL,
    user_category_id bigint NOT NULL,
    PRIMARY KEY (place_id, user_category_id),
    CONSTRAINT fk_user_category_places_user_category_id FOREIGN KEY (user_category_id) REFERENCES user_categories (id),
    CONSTRAINT fk_user_category_places_place_id FOREIGN KEY (place_id) REFERENCES places (place_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE wanted (
    id bigint NOT NULL AUTO_INCREMENT,
    author varchar(255) NOT NULL,
    category varchar(255) NOT NULL,
    content text,
    content_toxic bit(1) NOT NULL,
    content_toxic_clean double,
    content_toxic_level varchar(255),
    content_toxic_malicious double,
    content_toxic_reason varchar(255),
    created_at datetime(6) NOT NULL,
    department varchar(255),
    desired_condition varchar(255),
    price int NOT NULL,
    title varchar(255) NOT NULL,
    updated_at datetime(6) NOT NULL,
    requester_id bigint NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_wanted_requester_id FOREIGN KEY (requester_id) REFERENCES users (id),
    CONSTRAINT chk_wanted_price CHECK (price >= 0 AND price <= 1000000000)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE chat_room (
    id bigint NOT NULL AUTO_INCREMENT,
    created_at varchar(255),
    user_a_id bigint,
    user_b_id bigint,
    buyer_id bigint,
    sale_post_id bigint,
    seller_id bigint,
    PRIMARY KEY (id),
    CONSTRAINT fk_chat_room_sale_post_id FOREIGN KEY (sale_post_id) REFERENCES sale_post (post_id),
    CONSTRAINT fk_chat_room_buyer_id FOREIGN KEY (buyer_id) REFERENCES users (id),
    CONSTRAINT fk_chat_room_seller_id FOREIGN KEY (seller_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE peer_reviews (
    peer_review_id bigint NOT NULL AUTO_INCREMENT,
    created_at datetime(6) NOT NULL,
    rating_keywords longtext,
    rating_label enum('BAD', 'BEST', 'GOOD', 'WORST') NOT NULL,
    rating_score decimal(3,2) NOT NULL,
    target_role enum('BUYER', 'SELLER') NOT NULL,
    reviewer_id bigint NOT NULL,
    post_id bigint NOT NULL,
    target_user_id bigint NOT NULL,
    PRIMARY KEY (peer_review_id),
    UNIQUE KEY uk_reviewer_post_role (reviewer_id, post_id, target_role),
    KEY idx_peer_reviews_target_user (target_user_id),
    KEY idx_peer_reviews_post_id (post_id),
    KEY idx_peer_reviews_target_created (target_user_id, created_at),
    CONSTRAINT fk_peer_reviews_target_user_id FOREIGN KEY (target_user_id) REFERENCES users (id),
    CONSTRAINT fk_peer_reviews_post_id FOREIGN KEY (post_id) REFERENCES sale_post (post_id),
    CONSTRAINT fk_peer_reviews_reviewer_id FOREIGN KEY (reviewer_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE post_image (
    post_image_id bigint NOT NULL AUTO_INCREMENT,
    image_url varchar(2048) NOT NULL,
    post_id bigint NOT NULL,
    PRIMARY KEY (post_image_id),
    CONSTRAINT fk_post_image_post_id FOREIGN KEY (post_id) REFERENCES sale_post (post_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE post_like (
    post_like_id bigint NOT NULL AUTO_INCREMENT,
    created_at datetime(6) NOT NULL,
    post_id bigint NOT NULL,
    user_id bigint NOT NULL,
    PRIMARY KEY (post_like_id),
    UNIQUE KEY uk_post_like_user_post (user_id, post_id),
    CONSTRAINT fk_post_like_post_id FOREIGN KEY (post_id) REFERENCES sale_post (post_id),
    CONSTRAINT fk_post_like_user_id FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE recently_viewed_post (
    recent_id bigint NOT NULL AUTO_INCREMENT,
    created_at datetime(6) NOT NULL,
    viewed_at datetime(6) NOT NULL,
    post_id bigint NOT NULL,
    user_id bigint NOT NULL,
    PRIMARY KEY (recent_id),
    UNIQUE KEY uk_recent_user_post (user_id, post_id),
    KEY idx_recent_user_viewed_at (user_id, viewed_at DESC),
    CONSTRAINT fk_recently_viewed_post_user_id FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_recently_viewed_post_post_id FOREIGN KEY (post_id) REFERENCES sale_post (post_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE chat_message (
    message_id bigint NOT NULL AUTO_INCREMENT,
    is_read bit(1) NOT NULL,
    message tinytext NOT NULL,
    sent_at datetime(6) NOT NULL,
    chat_room_id bigint NOT NULL,
    receiver_id bigint NOT NULL,
    post_id bigint NOT NULL,
    sender_id bigint NOT NULL,
    PRIMARY KEY (message_id),
    CONSTRAINT fk_chat_message_receiver_id FOREIGN KEY (receiver_id) REFERENCES users (id),
    CONSTRAINT fk_chat_message_sender_id FOREIGN KEY (sender_id) REFERENCES users (id),
    CONSTRAINT fk_chat_message_post_id FOREIGN KEY (post_id) REFERENCES sale_post (post_id),
    CONSTRAINT fk_chat_message_chat_room_id FOREIGN KEY (chat_room_id) REFERENCES chat_room (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE chat_reservation (
    id bigint NOT NULL AUTO_INCREMENT,
    cancel_reason varchar(255),
    created_at datetime(6) NOT NULL,
    created_by_user_id bigint,
    meet_type varchar(10),
    offcampus_station_code varchar(64),
    oncampus_place_code varchar(64),
    place_label varchar(255),
    reserved_at datetime(6) NOT NULL,
    status enum('CANCELED', 'COMPLETED', 'CONFIRMED', 'REQUESTED') NOT NULL,
    updated_at datetime(6) NOT NULL,
    chat_room_id bigint NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_chat_reservation_chat_room_id FOREIGN KEY (chat_room_id) REFERENCES chat_room (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE report (
    id bigint NOT NULL AUTO_INCREMENT,
    created_at datetime(6) NOT NULL,
    detail text,
    reason enum('ABUSE', 'FRAUD', 'OTHER', 'SPAM') NOT NULL,
    type enum('CHAT_ROOM', 'SALE_POST', 'WANTED') NOT NULL,
    updated_at datetime(6) NOT NULL,
    chat_room_id bigint,
    reported_user_id bigint,
    reporter_id bigint NOT NULL,
    sale_post_id bigint,
    wanted_id bigint,
    PRIMARY KEY (id),
    UNIQUE KEY uk_type_reporter_sale_post (type, reporter_id, sale_post_id),
    UNIQUE KEY uk_type_reporter_wanted (type, reporter_id, wanted_id),
    UNIQUE KEY uk_type_reporter_user_chat (type, reporter_id, reported_user_id, chat_room_id),
    CONSTRAINT fk_report_reported_user_id FOREIGN KEY (reported_user_id) REFERENCES users (id),
    CONSTRAINT fk_report_wanted_id FOREIGN KEY (wanted_id) REFERENCES wanted (id),
    CONSTRAINT fk_report_sale_post_id FOREIGN KEY (sale_post_id) REFERENCES sale_post (post_id),
    CONSTRAINT fk_report_chat_room_id FOREIGN KEY (chat_room_id) REFERENCES chat_room (id),
    CONSTRAINT fk_report_reporter_id FOREIGN KEY (reporter_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
