package com.mkp.post.service;

import com.mkp.common.dto.ChallengeVO;
import com.mkp.common.dto.CheckinOverviewVO;
import com.mkp.common.dto.CheckinResultVO;
import com.mkp.common.dto.RankItemVO;
import com.mkp.common.result.R;

import java.util.List;

public interface CheckinService {

    /** 挑战列表：带当前用户的参与状态（连续天数、今天是否已打卡） */
    R<List<ChallengeVO>> listChallenges(Long userId);

    /** 我的打卡总览：累计、连续、热力图、徽章墙 */
    R<CheckinOverviewVO> overview(Long userId);

    /** 参加挑战（幂等：已参加直接返回成功） */
    R<Void> join(Long userId, Long challengeId);

    /** 今日打卡：写记录 + 更新连续天数 + 结算徽章 */
    R<CheckinResultVO> checkin(Long userId, Long challengeId, String content, List<String> images);

    /** 排行榜：Redis ZSet 优先，不可用时回退数据库 */
    R<List<RankItemVO>> rank(Long challengeId, Long userId);

    /** 我在某个挑战下最近的打卡日期 */
    R<List<String>> myDates(Long userId, Long challengeId, int limit);
}
