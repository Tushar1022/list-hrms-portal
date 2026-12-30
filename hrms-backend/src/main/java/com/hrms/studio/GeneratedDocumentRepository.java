package com.hrms.studio;

import com.hrms.common.BaseRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface GeneratedDocumentRepository extends BaseRepository<GeneratedDocument> {

    Optional<GeneratedDocument> findByVerificationToken(String verificationToken);

    Optional<GeneratedDocument> findByReferenceNo(String referenceNo);

    List<GeneratedDocument> findByEmployeeIdOrderByGeneratedAtDesc(Long employeeId);

    @Query("select d.documentType as type, count(d) as total from GeneratedDocument d group by d.documentType")
    List<Object[]> countByType();

    @Query("select d.format as format, count(d) as total from GeneratedDocument d group by d.format")
    List<Object[]> countByFormat();

    @Query("select d.documentType as type, d.format as format, count(d) as total from GeneratedDocument d group by d.documentType, d.format")
    List<Object[]> countByTypeAndFormat();
}
