package com.mkp.common.dto;

/**
 * 打卡排行榜条目。
 */
public class RankItemVO {
    private int rank;
    private Long userId;
    private String nickname;
    private String avatar;
    private int streak;
    private int totalCount;
    private boolean me;

    public int getRank() { return rank; }
    public void setRank(int rank) { this.rank = rank; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getAvatar() { return avatar; }
    public void setAvatar(String avatar) { this.avatar = avatar; }
    public int getStreak() { return streak; }
    public void setStreak(int streak) { this.streak = streak; }
    public int getTotalCount() { return totalCount; }
    public void setTotalCount(int totalCount) { this.totalCount = totalCount; }
    public boolean isMe() { return me; }
    public void setMe(boolean me) { this.me = me; }
}
