package com.femora.backend.community;

import com.femora.backend.community.service.CommunityPostService;
import com.femora.backend.community.service.CommunityInteractionService;
import com.femora.backend.community.service.CommunityReportService;
import com.femora.backend.community.enums.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="COMMUNITY_TEST_URL", matches="jdbc:mysql://127[.]0[.]0[.]1:[0-9]+/community_test")
@SpringBootTest(properties={"spring.datasource.url=${COMMUNITY_TEST_URL}", "spring.jpa.hibernate.ddl-auto=update",
    "spring.jpa.properties.hibernate.session_factory.statement_inspector=com.femora.backend.community.CommunityApprovalTest$LockCheck"})
class CommunityApprovalTest {
    public static class LockCheck implements org.hibernate.resource.jdbc.spi.StatementInspector {
        public String inspect(String sql) {
            assertFalse(sql.toLowerCase(java.util.Locale.ROOT).matches("(?s).*for\\s+update\\s+of\\s+.*"),sql);
            return sql;
        }
    }
    @Autowired CommunityPostService service;
    @Autowired CommunityInteractionService interactions;
    @Autowired CommunityReportService reports;
    @Autowired JdbcTemplate db;

    void signIn(long id) {
        var jwt = Jwt.withTokenValue("local").header("alg","none").subject(String.valueOf(id)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    @Test void onlyApprovedPostsAppearAndNotifyOnce() {
        for (int i=1;i<=3;i++) {
            db.update("INSERT INTO users(id,name,email,password,role,is_official) VALUES(?,?,?,?,?,?)",
                    i,"test"+i,"test"+i+"@example.invalid","unused",i==2?"ADMIN":"USER",i==2);
        }
        signIn(1);
        var post=service.create(new CommunityPostService.CreatePost("Test","Synthetic post",CommunityCategory.PERIOD_CARE,false));
        assertEquals(ModerationStatus.PENDING,post.status());
        signIn(3);
        assertTrue(service.feed(null,0,10).isEmpty());
        assertEquals(403,assertThrows(ResponseStatusException.class,()->service.moderate(post.id(),ModerationStatus.PUBLISHED)).getStatusCode().value());
        signIn(2);
        assertEquals(post.id(),service.pending(0,10).getContent().get(0).id());
        service.moderate(post.id(),ModerationStatus.PUBLISHED);
        assertTrue(service.pending(0,10).isEmpty());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.moderate(post.id(),ModerationStatus.PUBLISHED)).getStatusCode().value());
        signIn(3);
        assertEquals(post.id(),service.feed(null,0,10).getContent().get(0).id());
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM notifications WHERE user_id=1 AND type='POST_APPROVED' AND reference_id=?",Integer.class,post.id()));
        var comment=interactions.createComment(post.id(),new CommunityInteractionService.CreateComment("Test comment",false));
        signIn(2);
        assertEquals(ModerationStatus.PUBLISHED,interactions.moderate(comment.id(),ModerationStatus.PUBLISHED).status());
        signIn(3);
        var receipt=reports.create(post.id(),false,new CommunityReportService.CreateReport("SPAM",null));
        signIn(2);
        reports.resolve(receipt.id(),false);
        assertEquals("DISMISSED",db.queryForObject("SELECT status FROM community_reports WHERE id=?",String.class,receipt.id()));
    }
}
