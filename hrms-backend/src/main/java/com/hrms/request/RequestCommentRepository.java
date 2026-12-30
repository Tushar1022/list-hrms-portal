package com.hrms.request;

import com.hrms.common.BaseRepository;

import java.util.List;

public interface RequestCommentRepository extends BaseRepository<RequestComment> {
    List<RequestComment> findByRequestIdOrderByCreatedAtAsc(Long requestId);
}
