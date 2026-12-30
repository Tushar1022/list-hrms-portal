package com.hrms.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.hrms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "request_comments", indexes = {
        @Index(name = "idx_request_comment_request", columnList = "request_id"),
        @Index(name = "idx_request_comment_author", columnList = "author_id")
})
@Getter
@Setter
public class RequestComment extends BaseEntity {

    @Column(name = "request_id", nullable = false)
    private Long requestId;

    @Column(name = "author_id")
    private Long authorId;

    @Column(name = "author_name", length = 150)
    private String authorName;

    @Column(nullable = false, length = 2000)
    private String comment;

    @JsonProperty("isInternal")
    @JsonAlias("internal")
    @Column(name = "is_internal")
    private boolean internal;
}
