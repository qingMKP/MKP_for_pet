package com.mkp.common.dto;

/**
 * 打卡挑战卡片：挑战定义 + 当前用户在该挑战下的参与状态。
 */
public class ChallengeVO {
    private Long id;
    private String code;
    private String title;
    private String subtitle;
    private String category;
    private String icon;
    private Integer targetDays;
    private String description;
    private Integer participantCount;

    private boolean joined;
    private int streak;
    private int maxStreak;
    private int totalCount;
    private boolean todayChecked;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getSubtitle() { return subtitle; }
    public void setSubtitle(String subtitle) { this.subtitle = subtitle; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }
    public Integer getTargetDays() { return targetDays; }
    public void setTargetDays(Integer targetDays) { this.targetDays = targetDays; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getParticipantCount() { return participantCount; }
    public void setParticipantCount(Integer participantCount) { this.participantCount = participantCount; }
    public boolean isJoined() { return joined; }
    public void setJoined(boolean joined) { this.joined = joined; }
    public int getStreak() { return streak; }
    public void setStreak(int streak) { this.streak = streak; }
    public int getMaxStreak() { return maxStreak; }
    public void setMaxStreak(int maxStreak) { this.maxStreak = maxStreak; }
    public int getTotalCount() { return totalCount; }
    public void setTotalCount(int totalCount) { this.totalCount = totalCount; }
    public boolean isTodayChecked() { return todayChecked; }
    public void setTodayChecked(boolean todayChecked) { this.todayChecked = todayChecked; }
}
