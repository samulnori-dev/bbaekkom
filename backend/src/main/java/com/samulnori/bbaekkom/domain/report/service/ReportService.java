package com.samulnori.bbaekkom.domain.report.service;

import com.samulnori.bbaekkom.common.exception.BbaekkomException;
import com.samulnori.bbaekkom.common.exception.ErrorCode;
import com.samulnori.bbaekkom.common.util.OwnershipValidator;
import com.samulnori.bbaekkom.common.util.SqidsUtils;
import com.samulnori.bbaekkom.domain.chat.entity.ChatSession;
import com.samulnori.bbaekkom.domain.chat.repository.ChatSessionRepository;
import com.samulnori.bbaekkom.domain.profile.entity.Profile;
import com.samulnori.bbaekkom.domain.report.dto.response.DailyChatSessionDto;
import com.samulnori.bbaekkom.domain.report.dto.response.DailyReportDto;
import com.samulnori.bbaekkom.domain.report.dto.response.DailyReportListResponse;
import com.samulnori.bbaekkom.domain.report.dto.response.MonthlyReportResponse;
import com.samulnori.bbaekkom.domain.report.dto.response.WeeklyReportDetailResponse;
import com.samulnori.bbaekkom.domain.report.dto.response.WeeklyReportDto;
import com.samulnori.bbaekkom.domain.report.entity.Report;
import com.samulnori.bbaekkom.domain.report.entity.ReportDevelopmentLevel;
import com.samulnori.bbaekkom.domain.report.entity.ReportEmotion;
import com.samulnori.bbaekkom.domain.report.entity.ReportGuide;
import com.samulnori.bbaekkom.domain.report.entity.ReportKeyword;
import com.samulnori.bbaekkom.domain.report.repository.ReportDevelopmentLevelRepository;
import com.samulnori.bbaekkom.domain.report.repository.ReportEmotionRepository;
import com.samulnori.bbaekkom.domain.report.repository.ReportGuideRepository;
import com.samulnori.bbaekkom.domain.report.repository.ReportKeywordRepository;
import com.samulnori.bbaekkom.domain.report.repository.ReportRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private final ReportRepository reportRepository;
    private final ChatSessionRepository chatSessionRepository;
    private final ReportKeywordRepository reportKeywordRepository;
    private final ReportGuideRepository reportGuideRepository;
    private final ReportEmotionRepository reportEmotionRepository;
    private final ReportDevelopmentLevelRepository reportDevelopmentLevelRepository;
    private final OwnershipValidator ownershipValidator;
    private final SqidsUtils sqidsUtils;

    /**
     * 월 별 리포트 생성 여부 조회 API
     *
     * @param profileId 프로필 ID
     * @param year 조회할 년도 (선택)
     * @param month 조회할 월 (선택)
     * @return 월 별 리포트 생성 여부 조회 결과
     */
    public MonthlyReportResponse getMonthlyReportStatus(Long userId, Long profileId, Integer year, Integer month) {
        ownershipValidator.validateProfileOwner(profileId, userId);

        LocalDate now = LocalDate.now();
        int targetYear = (year != null) ? year : now.getYear();
        int targetMonth = (month != null) ? month : now.getMonthValue();

        if (targetMonth < 1 || targetMonth > 12) {
            throw new BbaekkomException(ErrorCode.INVALID_INPUT_VALUE);
        }

        YearMonth yearMonth = YearMonth.of(targetYear, targetMonth);
        LocalDate startDate = yearMonth.atDay(1);
        LocalDate endDate = yearMonth.atEndOfMonth();

        // 1. 해당 월에 생성된 ChatSessions 조회
        List<ChatSession> chatSessions = chatSessionRepository.findByProfileIdAndDateRange(
                profileId, 
                startDate.atStartOfDay(), 
                endDate.plusDays(1).atStartOfDay()
        );

        // 2. 해당 월에 생성된 Weekly Reports 조회
        LocalDateTime startDateTime = startDate.atStartOfDay();
        LocalDateTime endDateTime = endDate.plusDays(1).atStartOfDay();
        
        List<Report> reports = reportRepository.findByProfileIdAndCreatedAtRange(
                profileId, 
                startDateTime, 
                endDateTime
        );

        // 3. 날짜별로 ChatSession 그룹화
        Map<LocalDate, List<ChatSession>> sessionsByDate = chatSessions.stream()
                .collect(Collectors.groupingBy(cs -> cs.getStartedAt().toLocalDate()));

        // 4. 응답 데이터 조립
        List<DailyReportDto> days = new ArrayList<>();
        for (int i = 1; i <= yearMonth.lengthOfMonth(); i++) {
            LocalDate date = yearMonth.atDay(i);
            
            List<ChatSession> dailySessions = sessionsByDate.getOrDefault(date, Collections.emptyList());
            
            Long weeklyReportId = null;
            for (Report report : reports) {
                if (report.getCreatedAt().toLocalDate().equals(date)) {
                    weeklyReportId = report.getId();
                    break; // 하나의 일자는 하나의 주간 레포트에 속한다고 가정 (이 날짜에 생성된 리포트 기준)
                }
            }
            
            days.add(DailyReportDto.builder()
                    .date(date)
                    .dailyReportCount(dailySessions.size())
                    .dailyChatSessionIds(dailySessions.stream()
                            .map(chatSession -> sqidsUtils.encode(chatSession.getId()))
                            .collect(Collectors.toList()))
                    .weeklyReportId(weeklyReportId)
                    .build());
        }

        return MonthlyReportResponse.builder()
                .year(targetYear)
                .month(targetMonth)
                .days(days)
                .build();
    }

    /**
     * 일 별 리포트 목록 조회 API
     *
     * @param profileId 프로필 ID
     * @param date 조회할 날짜
     * @return 일 별 리포트 목록 조회 결과
     */
    public DailyReportListResponse getDailyReportList(Long userId, Long profileId, LocalDate date) {
        ownershipValidator.validateProfileOwner(profileId, userId);

        // 1. 해당 날짜의 ChatSessions 조회
        LocalDateTime startDate = date.atStartOfDay();
        LocalDateTime endDate = date.plusDays(1).atStartOfDay();
        
        List<ChatSession> chatSessions = chatSessionRepository.findByProfileIdAndDateRange(
                profileId, startDate, endDate
        );

        List<DailyChatSessionDto> dailyReports = chatSessions.stream()
                .map(cs -> DailyChatSessionDto.builder()
                        .chatSessionId(sqidsUtils.encode(cs.getId()))
                        .characterId(cs.getCharacter().getId())
                        .characterName(cs.getCharacter().getCharacterName())
                        .characterImageUrl(cs.getCharacter().getCharacterImageUrl())
                        .thumbnailImageUrl(cs.getCharacter().getThumbnailImageUrl())
                        .startedAt(cs.getStartedAt())
                        .endedAt(cs.getEndedAt())
                        .conversationSummary(cs.getConversationSummary())
                        .build())
                .collect(Collectors.toList());

        // 2. 해당 날짜에 생성된 Weekly Report 조회
        List<Report> reports = reportRepository.findByProfileIdAndCreatedAtRange(
                profileId, startDate, endDate
        );

        WeeklyReportDto weeklyReportDto = null;
        if (!reports.isEmpty()) {
            Report report = reports.get(0); // 하나의 날짜는 하나의 주간 리포트에 속한다고 가정
            weeklyReportDto = WeeklyReportDto.builder()
                    .reportId(report.getId())
                    .periodStartDate(report.getPeriodStartDate())
                    .periodEndDate(report.getPeriodEndDate())
                    .totalChatSessions(report.getTotalChatSessions())
                    .totalChatDurationSeconds(report.getTotalChatDurationSeconds())
                    .createdAt(report.getCreatedAt())
                    .build();
        }

        return DailyReportListResponse.builder()
                .date(date)
                .dailyReports(dailyReports)
                .weeklyReport(weeklyReportDto)
                .build();
    }

    /**
     * 주간 리포트 상세 조회 API
     *
     * @param profileId 프로필 ID
     * @param reportId 리포트 ID
     * @return 주간 리포트 상세 정보
     */
    public WeeklyReportDetailResponse getWeeklyReportDetail(Long userId, Long profileId, Long reportId) {
        ownershipValidator.validateProfileOwner(profileId, userId);

        Report report = reportRepository.findByIdWithProfile(reportId)
                .orElseThrow(() -> new BbaekkomException(ErrorCode.REPORT_NOT_FOUND));

        if (!report.getProfile().getId().equals(profileId)) {
            throw new BbaekkomException(ErrorCode.FORBIDDEN);
        }

        Profile profile = report.getProfile();

        // 1. Keywords
        List<ReportKeyword> keywords = reportKeywordRepository.findByReportIdOrderByFrequencyDesc(reportId);
        List<WeeklyReportDetailResponse.TopWordDto> topWords = keywords.stream()
                .map(kw -> WeeklyReportDetailResponse.TopWordDto.builder()
                        .reportKeywordId(kw.getId())
                        .keyword(kw.getKeyword())
                        .frequency(kw.getFrequency())
                        .build())
                .collect(Collectors.toList());

        WeeklyReportDetailResponse.KeywordDto keywordDto = WeeklyReportDetailResponse.KeywordDto.builder()
                .totalWordSpoken(report.getTotalWordsSpoken())
                .topWords(topWords)
                .build();

        // 2. Parenting Recommendations
        List<ReportGuide> guides = reportGuideRepository.findByReportId(reportId);
        List<WeeklyReportDetailResponse.ParentingGuideDto> parentingGuides = guides.stream()
                .map(g -> WeeklyReportDetailResponse.ParentingGuideDto.builder()
                        .category(g.getCategory().name())
                        .content(g.getContent())
                        .build())
                .collect(Collectors.toList());

        WeeklyReportDetailResponse.ParentingRecommendationDto parentingDto = WeeklyReportDetailResponse.ParentingRecommendationDto.builder()
                .parentingGuides(parentingGuides)
                .parentingRecommendationSummary(report.getParentingRecommendationSummary())
                .build();

        // 3. Emotion State
        List<ReportEmotion> reportEmotions = reportEmotionRepository.findByReportIdWithEmotion(reportId);
        List<WeeklyReportDetailResponse.EmotionScoreDto> emotionScores = reportEmotions.stream()
                .map(re -> WeeklyReportDetailResponse.EmotionScoreDto.builder()
                        .emotionName(re.getEmotion().getEmotionName())
                        .score(re.getScore())
                        .build())
                .collect(Collectors.toList());

        WeeklyReportDetailResponse.EmotionStateDto emotionDto = WeeklyReportDetailResponse.EmotionStateDto.builder()
                .emotionScores(emotionScores)
                .emotionSummary(report.getEmotionSummary())
                .build();

        // 4. Development Status
        Optional<ReportDevelopmentLevel> devLevelOpt = reportDevelopmentLevelRepository.findByReportId(reportId);
        WeeklyReportDetailResponse.DevelopmentStatusDto devStatusDto = devLevelOpt.map(dev -> 
                WeeklyReportDetailResponse.DevelopmentStatusDto.builder()
                        .mluScore(dev.getMluScore())
                        .sentenceCompletenessPct(dev.getSentenceCompletenessPct())
                        .contextUnderstandingScore(dev.getContextUnderstandingScore())
                        .developmentSummary(report.getDevelopmentSummary())
                        .build()
        ).orElseGet(() -> 
                WeeklyReportDetailResponse.DevelopmentStatusDto.builder()
                        .developmentSummary(report.getDevelopmentSummary())
                        .build()
        );

        return WeeklyReportDetailResponse.builder()
                .profileId(profile.getId())
                .name(profile.getName())
                .birthDate(profile.getBirthDate())
                .gender(profile.getGender().name())
                .reportId(report.getId())
                .periodStartDate(report.getPeriodStartDate())
                .periodEndDate(report.getPeriodEndDate())
                .totalChatSessions(report.getTotalChatSessions())
                .totalChatDurationSeconds(report.getTotalChatDurationSeconds())
                .daysAfterBirth(report.getDaysAfterBirth())
                .developmentLevelSnapshot(report.getDevelopmentLevelSnapshot())
                .createdAt(report.getCreatedAt())
                .keywords(keywordDto)
                .parentingRecommendation(parentingDto)
                .emotionState(emotionDto)
                .developmentStatus(devStatusDto)
                .build();
    }
}
