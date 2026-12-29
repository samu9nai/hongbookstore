package com.hongik.books.domain.post.repository;

import com.hongik.books.domain.post.domain.SalePost;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

/**
 * SalePost 엔티티를 위한 JPA 레포지토리
 */
public interface SalePostRepository extends JpaRepository<SalePost, Long>, JpaSpecificationExecutor<SalePost> {
    // 삭제한 게시글은 제외. 채팅·거래 기록에서 게시글을 찾을 때는 findById를 쓴다
    Optional<SalePost> findByIdAndDeletedAtIsNull(Long id);

    // 특정 판매자가 작성한 모든 게시글을 최신순으로 조회
    List<SalePost> findAllBySellerIdAndDeletedAtIsNullOrderByCreatedAtDesc(Long sellerId);

    Page<SalePost> findAllBySellerIdAndDeletedAtIsNull(Long sellerId, Pageable pageable);
}
