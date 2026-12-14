package com.mkp.common.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * 打卡总览：连续天数、累计次数、最近 12 周热力图、徽章墙。
 */
public class CheckinOverviewVO {
    private int totalCount;
    private int currentStreak;
    private int maxStreak;
    private boolean todayChecked;
    private int activeChallenges;
    private List<HeatCell> heatmap = new ArrayList<>();
    private List<BadgeItem> badges = new ArrayList<>();

    public int getTotalCount() { return totalCount; }
    public void setTotalCount(int totalCount) { this.totalCount = totalCount; }
    public int getCurrentStreak() { return currentStreak; }
    public void setCurrentStreak(int currentStreak) { this.currentStreak = currentStreak; }
    public int getMaxStreak() { return maxStreak; }
    public void setMaxStreak(int maxStreak) { this.maxStreak = maxStreak; }
    public boolean isTodayChecked() { return todayChecked; }
    public void setTodayChecked(boolean todayChecked) { this.todayChecked = todayChecked; }
    public int getActiveChallenges() { return activeChallenges; }
    public void setActiveChallenges(int activeChallenges) { this.activeChallenges = activeChallenges; }
    public List<HeatCell> getHeatmap() { return heatmap; }
    public void setHeatmap(List<HeatCell> heatmap) { this.heatmap = heatmap; }
    public List<BadgeItem> getBadges() { return badges; }
    public void setBadges(List<BadgeItem> badges) { this.badges = badges; }

    /** 热力图单元格：某一天打了几次卡 */
    public static class HeatCell {
        private String date;
        private int count;

        public HeatCell() {}

        public HeatCell(String date, int count) {
            this.date = date;
            this.count = count;
        }

        public String getDate() { return date; }
        public void setDate(String date) { this.date = date; }
        public int getCount() { return count; }
        public void setCount(int count) { this.count = count; }
    }
}
