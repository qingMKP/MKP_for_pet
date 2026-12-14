package com.mkp.post.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mkp.common.dto.BadgeItem;
import com.mkp.common.dto.ChallengeVO;
import com.mkp.common.dto.CheckinOverviewVO;
import com.mkp.common.dto.CheckinResultVO;
import com.mkp.common.dto.RankItemVO;
import com.mkp.common.dto.UserVO;
import com.mkp.common.entity.Badge;
import com.mkp.common.entity.Challenge;
import com.mkp.common.entity.ChallengeParticipant;
import com.mkp.common.entity.CheckinRecord;
import com.mkp.common.entity.Post;
import com.mkp.common.result.R;
import com.mkp.post.mapper.BadgeMapper;
import com.mkp.post.mapper.ChallengeMapper;
import com.mkp.post.mapper.ChallengeParticipantMapper;
import com.mkp.post.mapper.CheckinRecordMapper;
import com.mkp.post.mapper.PostMapper;
import com.mkp.post.mapper.UserBadgeMapper;
import com.mkp.post.search.PostIndexEvent;
import com.mkp.post.service.CheckinService;
import com.mkp.post.utils.UserCacheService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class CheckinServiceImpl implements CheckinService {

    private static final String RANK_KEY = "checkin:rank:";
    private static final int HEATMAP_DAYS = 84;
    private static final int RANK_LIMIT = 10;

    private final ChallengeMapper challengeMapper;
    private final ChallengeParticipantMapper participantMapper;
    private final CheckinRecordMapper recordMapper;
    private final BadgeMapper badgeMapper;
    private final UserBadgeMapper userBadgeMapper;
    private final PostMapper postMapper;
    private final UserCacheService userCacheService;
    private final StringRedisTemplate redis;
    private final ApplicationEventPublisher eventPublisher;

    public CheckinServiceImpl(ChallengeMapper challengeMapper,
                              ChallengeParticipantMapper participantMapper,
                              CheckinRecordMapper recordMapper,
                              BadgeMapper badgeMapper,
                              UserBadgeMapper userBadgeMapper,
                              PostMapper postMapper,
                              UserCacheService userCacheService,
                              StringRedisTemplate redis,
                              ApplicationEventPublisher eventPublisher) {
        this.challengeMapper = challengeMapper;
        this.participantMapper = participantMapper;
        this.recordMapper = recordMapper;
        this.badgeMapper = badgeMapper;
        this.userBadgeMapper = userBadgeMapper;
        this.postMapper = postMapper;
        this.userCacheService = userCacheService;
        this.redis = redis;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public R<List<ChallengeVO>> listChallenges(Long userId) {
        List<Challenge> challenges = challengeMapper.selectList(
                new LambdaQueryWrapper<Challenge>()
                        .eq(Challenge::getStatus, 1)
                        .orderByAsc(Challenge::getSort));

        Map<Long, ChallengeParticipant> mine = new HashMap<>();
        if (userId != null) {
            for (ChallengeParticipant p : participantMapper.listByUser(userId)) {
                mine.put(p.getChallengeId(), p);
            }
        }

        LocalDate today = LocalDate.now();
        List<ChallengeVO> list = new ArrayList<>(challenges.size());
        for (Challenge c : challenges) {
            ChallengeVO vo = new ChallengeVO();
            vo.setId(c.getId());
            vo.setCode(c.getCode());
            vo.setTitle(c.getTitle());
            vo.setSubtitle(c.getSubtitle());
            vo.setCategory(c.getCategory());
            vo.setIcon(c.getIcon());
            vo.setTargetDays(c.getTargetDays());
            vo.setDescription(c.getDescription());
            vo.setParticipantCount(c.getParticipantCount());
            ChallengeParticipant p = mine.get(c.getId());
            if (p != null) {
                vo.setJoined(true);
                vo.setStreak(nvl(p.getStreak()));
                vo.setMaxStreak(nvl(p.getMaxStreak()));
                vo.setTotalCount(nvl(p.getTotalCount()));
                vo.setTodayChecked(today.equals(p.getLastCheckinDate()));
            }
            list.add(vo);
        }
        return R.ok(list);
    }

    @Override
    public R<CheckinOverviewVO> overview(Long userId) {
        List<ChallengeParticipant> mine = participantMapper.listByUser(userId);
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);

        CheckinOverviewVO vo = new CheckinOverviewVO();
        int total = 0;
        int currentStreak = 0;
        int maxStreak = 0;
        boolean todayChecked = false;
        for (ChallengeParticipant p : mine) {
            total += nvl(p.getTotalCount());
            maxStreak = Math.max(maxStreak, nvl(p.getMaxStreak()));
            if (today.equals(p.getLastCheckinDate())) {
                todayChecked = true;
            }
            // 连续天数只在「今天或昨天打过卡」时算有效，断签就当 0
            if (p.getLastCheckinDate() != null
                    && !p.getLastCheckinDate().isBefore(yesterday)) {
                currentStreak = Math.max(currentStreak, nvl(p.getStreak()));
            }
        }
        vo.setTotalCount(total);
        vo.setCurrentStreak(currentStreak);
        vo.setMaxStreak(maxStreak);
        vo.setTodayChecked(todayChecked);
        vo.setActiveChallenges(mine.size());

        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Map<String, Object> row : recordMapper.heatmap(userId, today.minusDays(HEATMAP_DAYS - 1))) {
            counts.put(String.valueOf(row.get("d")), ((Number) row.get("c")).intValue());
        }
        List<CheckinOverviewVO.HeatCell> cells = new ArrayList<>(HEATMAP_DAYS);
        for (int i = HEATMAP_DAYS - 1; i >= 0; i--) {
            String date = today.minusDays(i).toString();
            cells.add(new CheckinOverviewVO.HeatCell(date, counts.getOrDefault(date, 0)));
        }
        vo.setHeatmap(cells);
        vo.setBadges(badgeWall(userId));
        return R.ok(vo);
    }

    @Override
    public R<Void> join(Long userId, Long challengeId) {
        Challenge challenge = challengeMapper.selectById(challengeId);
        if (challenge == null || challenge.getStatus() != 1) {
            return R.fail(404, "挑战不存在或已下架");
        }
        ensureParticipant(userId, challengeId);
        return R.ok();
    }

    @Override
    @Transactional
    public R<CheckinResultVO> checkin(Long userId, Long challengeId, String content, List<String> images) {
        Challenge challenge = challengeMapper.selectById(challengeId);
        if (challenge == null || challenge.getStatus() != 1) {
            return R.fail(404, "挑战不存在或已下架");
        }
        ensureParticipant(userId, challengeId);

        LocalDate today = LocalDate.now();
        CheckinRecord record = new CheckinRecord();
        record.setChallengeId(challengeId);
        record.setUserId(userId);
        record.setCheckinDate(today);
        record.setContent(content);
        record.setImages(images == null || images.isEmpty() ? null : String.join(",", images));
        try {
            recordMapper.insert(record);
        } catch (DuplicateKeyException e) {
            return R.fail("今天已经打过卡啦，明天再来");
        }

        // 行锁 + 事务：同一用户并发打卡时串行计算 streak，避免连续天数加两次
        ChallengeParticipant locked = participantMapper.lockOne(challengeId, userId);
        int newStreak = 1;
        if (locked != null) {
            boolean continued = locked.getLastCheckinDate() != null
                    && locked.getLastCheckinDate().equals(today.minusDays(1));
            newStreak = continued ? nvl(locked.getStreak()) + 1 : 1;
            locked.setStreak(newStreak);
            locked.setMaxStreak(Math.max(nvl(locked.getMaxStreak()), newStreak));
            locked.setTotalCount(nvl(locked.getTotalCount()) + 1);
            locked.setLastCheckinDate(today);
            participantMapper.updateById(locked);
        }

        int totalCount = locked == null ? 1 : nvl(locked.getTotalCount());
        List<BadgeItem> newBadges = settleBadges(userId, challengeId, newStreak, totalCount);
        Long postId = syncToSquare(userId, challenge, newStreak, content, images, record);

        increaseRank(challengeId, userId);

        CheckinResultVO result = new CheckinResultVO();
        result.setStreak(newStreak);
        result.setMaxStreak(locked == null ? newStreak : nvl(locked.getMaxStreak()));
        result.setTotalCount(totalCount);
        result.setTodayChecked(true);
        result.setNewBadges(newBadges);
        result.setPostId(postId);
        return R.ok(result);
    }

    @Override
    public R<List<RankItemVO>> rank(Long challengeId, Long userId) {
        List<ChallengeParticipant> ordered = rankFromRedis(challengeId);
        if (ordered.isEmpty()) {
            ordered = participantMapper.topParticipants(challengeId, RANK_LIMIT);
        }
        if (ordered.isEmpty()) {
            return R.ok(new ArrayList<>());
        }
        List<Long> ids = ordered.stream().map(ChallengeParticipant::getUserId).collect(Collectors.toList());
        Map<Long, UserVO> users = userCacheService.getByIds(ids);

        List<RankItemVO> list = new ArrayList<>(ordered.size());
        int index = 1;
        for (ChallengeParticipant p : ordered) {
            RankItemVO item = new RankItemVO();
            item.setRank(index++);
            item.setUserId(p.getUserId());
            UserVO u = users.get(p.getUserId());
            item.setNickname(u == null || u.getNickname() == null ? "匿名用户" : u.getNickname());
            item.setAvatar(u == null ? null : u.getAvatar());
            item.setStreak(nvl(p.getStreak()));
            item.setTotalCount(nvl(p.getTotalCount()));
            item.setMe(userId != null && userId.equals(p.getUserId()));
            list.add(item);
        }
        return R.ok(list);
    }

    @Override
    public R<List<String>> myDates(Long userId, Long challengeId, int limit) {
        int size = limit <= 0 || limit > 120 ? 60 : limit;
        return R.ok(recordMapper.recentDates(challengeId, userId, size));
    }

    private void ensureParticipant(Long userId, Long challengeId) {
        ChallengeParticipant existing = participantMapper.selectOne(
                new LambdaQueryWrapper<ChallengeParticipant>()
                        .eq(ChallengeParticipant::getChallengeId, challengeId)
                        .eq(ChallengeParticipant::getUserId, userId));
        if (existing != null) {
            return;
        }
        try {
            ChallengeParticipant p = new ChallengeParticipant();
            p.setChallengeId(challengeId);
            p.setUserId(userId);
            p.setStreak(0);
            p.setMaxStreak(0);
            p.setTotalCount(0);
            participantMapper.insert(p);
            challengeMapper.incrementParticipant(challengeId);
        } catch (DuplicateKeyException e) {
            // 并发下已经被别的线程插入，忽略
        }
    }

    private List<BadgeItem> settleBadges(Long userId, Long challengeId, int streak, int total) {
        List<Badge> badges = badgeMapper.selectList(
                new LambdaQueryWrapper<Badge>().orderByAsc(Badge::getSort));
        List<BadgeItem> newly = new ArrayList<>();
        for (Badge b : badges) {
            int value = "streak".equals(b.getRuleType()) ? streak : total;
            if (value < nvl(b.getThreshold())) {
                continue;
            }
            if (userBadgeMapper.insertIgnore(userId, b.getId(), challengeId) == 1) {
                newly.add(new BadgeItem(b.getCode(), b.getName(), b.getIcon(), b.getDescription(), true));
            }
        }
        return newly;
    }

    private List<BadgeItem> badgeWall(Long userId) {
        Set<Long> owned = new HashSet<>(userBadgeMapper.listBadgeIds(userId));
        List<Badge> badges = badgeMapper.selectList(
                new LambdaQueryWrapper<Badge>().orderByAsc(Badge::getSort));
        List<BadgeItem> list = new ArrayList<>(badges.size());
        for (Badge b : badges) {
            list.add(new BadgeItem(b.getCode(), b.getName(), b.getIcon(),
                    b.getDescription(), owned.contains(b.getId())));
        }
        return list;
    }

    /** 打卡内容同步到广场：内容非空才发帖，避免刷屏 */
    private Long syncToSquare(Long userId, Challenge challenge, int streak,
                              String content, List<String> images, CheckinRecord record) {
        if (content == null || content.isBlank()) {
            return null;
        }
        Post post = new Post();
        post.setUserId(userId);
        post.setContent("#" + challenge.getTitle().replace(" ", "") + " 打卡第 " + streak + " 天\n" + content.trim());
        post.setImages(images == null || images.isEmpty() ? "" : String.join(",", images));
        post.setStatus(1);
        post.setViewCount(0);
        post.setLikeCount(0);
        postMapper.insert(post);
        eventPublisher.publishEvent(new PostIndexEvent(post.getId()));

        record.setPostId(post.getId());
        recordMapper.updateById(record);
        return post.getId();
    }

    private void increaseRank(Long challengeId, Long userId) {
        try {
            String key = RANK_KEY + challengeId;
            redis.opsForZSet().incrementScore(key, String.valueOf(userId), 1);
            redis.expire(key, Duration.ofDays(120));
        } catch (Exception e) {
            log.warn("打卡榜单写入 Redis 失败，稍后由数据库兜底: {}", e.toString());
        }
    }

    private List<ChallengeParticipant> rankFromRedis(Long challengeId) {
        try {
            Set<String> ids = redis.opsForZSet().reverseRange(RANK_KEY + challengeId, 0, RANK_LIMIT - 1);
            if (ids == null || ids.isEmpty()) {
                return new ArrayList<>();
            }
            List<Long> userIds = ids.stream().map(Long::valueOf).collect(Collectors.toList());
            List<ChallengeParticipant> rows = participantMapper.selectList(
                    new LambdaQueryWrapper<ChallengeParticipant>()
                            .eq(ChallengeParticipant::getChallengeId, challengeId)
                            .in(ChallengeParticipant::getUserId, userIds));
            Map<Long, ChallengeParticipant> byUser = new HashMap<>();
            for (ChallengeParticipant p : rows) {
                byUser.put(p.getUserId(), p);
            }
            List<ChallengeParticipant> ordered = new ArrayList<>(userIds.size());
            for (Long id : userIds) {
                ChallengeParticipant p = byUser.get(id);
                if (p != null) {
                    ordered.add(p);
                }
            }
            return ordered;
        } catch (Exception e) {
            log.warn("打卡榜单读取 Redis 失败，回退数据库: {}", e.toString());
            return new ArrayList<>();
        }
    }

    private static int nvl(Integer value) {
        return value == null ? 0 : value;
    }
}
