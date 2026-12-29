package com.hongik.books.domain.wanted.repository;

import com.hongik.books.domain.wanted.domain.Wanted;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface WantedRepository extends JpaRepository<Wanted, Long>, JpaSpecificationExecutor<Wanted> {
    // 삭제한 글은 제외. 신고에서 글을 찾거나 관리자가 볼 때는 findById를 쓴다
    Optional<Wanted> findByIdAndDeletedAtIsNull(Long id);

    boolean existsByIdAndDeletedAtIsNull(Long id);
}
