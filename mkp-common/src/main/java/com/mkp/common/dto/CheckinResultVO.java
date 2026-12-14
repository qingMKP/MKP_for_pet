package com.mkp.common.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * 一次打卡之后返回的最新状态，前端直接用它刷新卡片与动画。
 */
public class CheckinResultVO {
    private int streak;
    private int maxStreak;
    private int totalCount;
    private boolean todayChecked = true;
    private Long postId;
    private List<BadgeItem> newBadges = new ArrayList<>();

    public int getStreak() { return streak; }
    public void setStreak(int streak) { this.streak = streak; }
    public int getMaxStreak() { return maxStreak; }
    public void setMaxStreak(int maxStreak) { this.maxStreak = maxStreak; }
    public int getTotalCount() { return totalCount; }
    public void setTotalCount(int totalCount) { this.totalCount = totalCount; }
    public boolean isTodayChecked() { return todayChecked; }
    public void setTodayChecked(boolean todayChecked) { this.todayChecked = todayChecked; }
    public Long getPostId() { return postId; }
    public void setPostId(Long postId) { this.postId = postId; }
    public List<BadgeItem> getNewBadges() { return newBadges; }
    public void setNewBadges(List<BadgeItem> newBadges) { this.newBadges = newBadges; }
}
