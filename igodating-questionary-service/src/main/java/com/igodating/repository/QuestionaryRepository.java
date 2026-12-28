package com.igodating.repository;

import com.igodating.model.Questionary;
import com.igodating.service.vector.FactorVector;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface QuestionaryRepository extends JpaRepository<Questionary, Long> {

    @Override
    @EntityGraph("questionary.simple")
    Optional<Questionary> findById(Long aLong);

    @Query(value = """
            select id
            from questionary q
            where q.vectors_initialized is false and q.status = 'PUBLISHED'
            limit 1
            for update
            """, nativeQuery = true)
    Long getPublishedQuestionaryWithUninitializedVectorWithLock();

    long countByVectorsInitializedTrue();

    @Query("""
            select new com.igodating.service.vector.FactorVector(q.id, q.rawFactorVector)
            from Questionary q
            where q.vectorsInitialized = true and q.id > :afterId
            order by q.id
            """)
    List<FactorVector> findRawFactorVectors(Long afterId, Limit limit);

    @Query("""
            select new com.igodating.service.vector.FactorVector(q.id, q.rawFactorVector)
            from Questionary q
            where q.vectorsInitialized = true
            order by q.id desc
            """)
    List<FactorVector> findLatestRawFactorVectors(Limit limit);
}
