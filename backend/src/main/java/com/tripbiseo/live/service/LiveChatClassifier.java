package com.tripbiseo.live.service;

import java.util.List;

import org.springframework.stereotype.Component;

import com.tripbiseo.common.ai.AiService;
import com.tripbiseo.common.exception.ApiException;
import com.tripbiseo.live.dto.ChatIntent;

import lombok.RequiredArgsConstructor;

/**
 * ④ 여행 중 채팅 말 분류: 추천(recommend) / 일정 바꾸기(change) / 질문(question).
 * 규칙 먼저 → 한 종류만 걸리면 확실해서 바로 결과 → 애매할 때만 Gemini(JSON, 고를 값 고정) → 서버가 값 확인 → 그래도 모르면 질문.
 * 근거: 자주 하는 말은 정해져 있어 규칙이 빠르고 늘 같은 결과. Gemini가 꺼져도 채팅이 돌아감. 좌표는 프롬프트에 넣지 않음.
 */
@Component
@RequiredArgsConstructor
public class LiveChatClassifier {

    private static final String[] RECOMMEND_WORDS = {"추천", "근처", "어디 가", "갈 만한", "갈만한", "먹을", "마실", "배고",
                                                     "가는 길", "들를", "들르", "다녀올"}; // 뒤 4개: AI에게 묻기 (11/08)
    private static final String[] CHANGE_WORDS = {"바꿔", "바꾸", "늦", "빼", "다시 짜", "일정 변경"};
    private static final String[] QUESTION_WORDS = {"몇 시", "몇시", "다음", "언제", "여유", "남았", "날씨", "비 와", "비와", "출발"};
    private static final String[] FOLLOW_WORDS = {"이 중", "이중", "그중", "그 중", "여기서", "거기서"}; // 앞 결과를 가리키는 말 (11/13)
    private static final String[] CATEGORIES = {"카페", "디저트", "식당", "술집"};
    private static final String DEFAULT_CATEGORY = "카페";

    private final AiService aiService;

    /** 앞 결과 안에서 다시 찾는 말인지 (앞 결과가 있고 "이 중에 …"처럼 말할 때) */
    public boolean isFollowUp(String message, List<String> prevPlaceIds) {
        boolean hasPrev = prevPlaceIds != null && !prevPlaceIds.isEmpty();
        return hasPrev && containsAny(message, FOLLOW_WORDS);
    }

    /**
     * 이어지는 질문은 추천으로 봄. "이 중에 제일 안 돌아가는 데"에는 '카페' 같은 말이 없어서
     * 장소 종류·분위기는 앞 질문까지 같이 보고 정함 (AI로 못 찾아 반경 묻기로 갈 때 씀)
     */
    public ChatIntent classifyFollowUp(String message, String prevMessage) {
        String both = prevMessage == null ? message : prevMessage + " " + message;
        return makeIntent("recommend", both);
    }

    /** 말 분류 */
    public ChatIntent classify(String message) {
        ChatIntent byRule = classifyByRule(message);
        if (byRule != null) {
            return byRule;
        }
        ChatIntent byAi = classifyByAi(message);
        return byAi != null ? byAi : makeIntent("question", message);
    }

    // ---------------------------------------------------------------- 규칙

    /** 낱말 규칙: 한 종류만 걸리면 그 종류, 아무것도 안 걸리거나 여러 종류면 null(애매) */
    private ChatIntent classifyByRule(String message) {
        // 장소 종류 + 추천 말이 같이 있으면 "다음·여유"가 섞여도 추천 ("다음 장소 근처 카페", 11/08)
        boolean isClearRecommend = findCategory(message) != null && containsAny(message, RECOMMEND_WORDS);
        if (isClearRecommend && !containsAny(message, CHANGE_WORDS)) {
            return makeIntent("recommend", message);
        }
        boolean isRecommend = containsAny(message, RECOMMEND_WORDS) || findCategory(message) != null;
        boolean isChange = containsAny(message, CHANGE_WORDS);
        boolean isQuestion = containsAny(message, QUESTION_WORDS);
        int matchCount = (isRecommend ? 1 : 0) + (isChange ? 1 : 0) + (isQuestion ? 1 : 0);
        if (matchCount != 1) {
            return null;
        }
        if (isRecommend) {
            return makeIntent("recommend", message);
        }
        return makeIntent(isChange ? "change" : "question", message);
    }

    /** 종류에 맞게 category까지 채운 결과 */
    private ChatIntent makeIntent(String kind, String message) {
        ChatIntent intent = new ChatIntent();
        intent.setKind(kind);
        if ("recommend".equals(kind)) {
            String category = findCategory(message);
            intent.setCategory(category == null ? DEFAULT_CATEGORY : category);
        }
        return intent;
    }

    /** 말에 들어간 장소 종류 (밥·맛집은 식당, 술·맥주는 술집) */
    private String findCategory(String message) {
        if (containsAny(message, new String[] {"카페", "커피"})) {
            return "카페";
        }
        if (containsAny(message, new String[] {"디저트", "빵", "케이크"})) {
            return "디저트";
        }
        if (containsAny(message, new String[] {"식당", "맛집", "밥", "점심", "저녁"})) {
            return "식당";
        }
        if (containsAny(message, new String[] {"술집", "술", "맥주", "와인"})) {
            return "술집";
        }
        return null;
    }

    private boolean containsAny(String message, String[] words) {
        for (String word : words) {
            if (message.contains(word)) {
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- Gemini (애매할 때만)

    /** Gemini 분류. 키가 없거나 실패하거나 값이 이상하면 null */
    private ChatIntent classifyByAi(String message) {
        if (!aiService.isReady()) {
            return null;
        }
        try {
            ChatIntent intent = aiService.askJson(makePrompt(message), ChatIntent.class);
            return isValid(intent) ? intent : null;
        } catch (ApiException e) {
            return null;
        }
    }

    /** 고를 값을 정해 주고 JSON으로만 답하게 함 (좌표·회원 정보 없음) */
    private String makePrompt(String message) {
        return "여행 중인 사용자의 말을 분류해. JSON으로만 답해.\n"
             + "kind: \"recommend\"(근처 장소를 찾아 달라) | \"change\"(일정을 바꾸고 싶다·늦었다) | \"question\"(그 밖의 질문) 중 하나\n"
             + "category: \"카페\" | \"디저트\" | \"식당\" | \"술집\" 중 하나 (recommend일 때만, 모르면 \"카페\")\n"
             + "사용자 말: \"" + message + "\"";
    }

    /** 서버 재확인: kind가 셋 중 하나, category는 정한 값만 남김 */
    private boolean isValid(ChatIntent intent) {
        if (intent == null || intent.getKind() == null) {
            return false;
        }
        String kind = intent.getKind();
        if (!kind.equals("recommend") && !kind.equals("change") && !kind.equals("question")) {
            return false;
        }
        if (kind.equals("recommend") && !isKnownCategory(intent.getCategory())) {
            intent.setCategory(DEFAULT_CATEGORY);
        }
        return true;
    }

    private boolean isKnownCategory(String category) {
        for (String known : CATEGORIES) {
            if (known.equals(category)) {
                return true;
            }
        }
        return false;
    }
}
