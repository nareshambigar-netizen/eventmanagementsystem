package com.eventmanagement.system;

import static org.junit.jupiter.api.Assertions.*;

import com.eventmanagement.system.entity.User;
import com.eventmanagement.system.repository.UserRepository;
import com.eventmanagement.system.service.NotificationService;
import com.eventmanagement.system.service.SocialService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@SpringBootTest
@Transactional
class SocialHubTests {

    @Autowired private SocialService socialService;
    @Autowired private UserRepository userRepository;
    @Autowired private NotificationService notificationService;

    private User createStudent(String prefix) {
        User u = new User();
        u.setName(prefix);
        u.setEmail(prefix + "+" + System.nanoTime() + "@gmail.com");
        u.setMobile("9" + String.format("%09d", Math.floorMod(System.nanoTime(), 1_000_000_000L)));
        u.setPassword(new BCryptPasswordEncoder().encode("secret1234"));
        u.setRole("STUDENT");
        u.setDepartment("Computer Science");
        u.setAccountStatus("APPROVED");
        return userRepository.saveAndFlush(u);
    }

    @Test
    void usernameFollowRequestAcceptPostLikeCommentSaveFlow() {
        User alice = createStudent("alice");
        User bob = createStudent("bob");

        Map<String, Object> uname = socialService.updateUsername(alice.getEmail(), "alice_campus");
        assertEquals("alice_campus", uname.get("username"));

        Map<String, Object> followRes = socialService.followUser(bob.getUserId(), alice.getEmail());
        assertEquals("PENDING", followRes.get("followStatus"));
        assertEquals(0L, followRes.get("followersCount"));

        List<Map<String, Object>> requests = socialService.getIncomingFollowRequests(bob.getEmail());
        assertEquals(1, requests.size());
        Long followId = ((Number) requests.get(0).get("followId")).longValue();
        Map<String, Object> acceptRes = socialService.acceptFollowRequest(followId, bob.getEmail());
        assertEquals(true, acceptRes.get("accepted"));
        assertEquals(1L, acceptRes.get("followersCount"));

        Map<String, Object> post = socialService.createPost(bob.getEmail(), "Excited for TechFest!", null, null, null);
        Long postId = ((Number) post.get("postId")).longValue();

        Map<String, Object> likeRes = socialService.toggleLike(postId, alice.getEmail());
        assertEquals(true, likeRes.get("liked"));
        assertEquals(1L, likeRes.get("likeCount"));

        Map<String, Object> comment = socialService.addComment(postId, alice.getEmail(), "See you there!");
        assertEquals("See you there!", comment.get("content"));

        Map<String, Object> saveRes = socialService.toggleSave(postId, alice.getEmail());
        assertEquals(true, saveRes.get("saved"));

        Map<String, Object> savedFeed = socialService.getFeed(alice.getEmail(), 0, 10, null, true);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> savedItems = (List<Map<String, Object>>) savedFeed.get("items");
        assertEquals(1, savedItems.size());

        assertTrue(notificationService.getUnreadCount(bob.getEmail()) >= 3);
        assertTrue(notificationService.markAllAsRead(bob.getEmail()) >= 3);
        assertEquals(0L, notificationService.getUnreadCount(bob.getEmail()));
    }

    @Test
    void messagingEnforcesConversationMembershipAndPostOwnership() {
        User alice = createStudent("msg-alice");
        User bob = createStudent("msg-bob");
        User eve = createStudent("msg-eve");

        Map<String, Object> conv = socialService.getOrCreateDirectConversation(alice.getEmail(), bob.getUserId());
        Long convId = ((Number) conv.get("conversationId")).longValue();

        Map<String, Object> sent = socialService.sendMessage(convId, alice.getEmail(), "Hello Bob!", null);
        assertEquals("Hello Bob!", sent.get("content"));
        assertEquals(1, socialService.getMessages(convId, bob.getEmail(), 0, 20).size());

        assertThrows(AccessDeniedException.class, () -> socialService.getMessages(convId, eve.getEmail(), 0, 20));
        assertThrows(AccessDeniedException.class, () -> socialService.sendMessage(convId, eve.getEmail(), "Intrude", null));

        Map<String, Object> post = socialService.createPost(bob.getEmail(), "Bob post", null, null, null);
        Long postId = ((Number) post.get("postId")).longValue();
        assertThrows(AccessDeniedException.class, () -> socialService.deletePost(postId, eve.getEmail()));
    }
}
