package com.igodating.service.impl;

import com.igodating.dto.questionarytype.view.RecommendationView;
import com.igodating.dto.recommendations.request.RecommendationsFilter;
import com.igodating.dto.recommendations.request.RecommendationsRequest;
import com.igodating.exception.ValidationException;
import com.igodating.model.AnswerOption;
import com.igodating.model.FilterType;
import com.igodating.model.Question;
import com.igodating.model.Questionary;
import com.igodating.model.QuestionaryFilter;
import com.igodating.model.QuestionaryType;
import com.igodating.service.QuestionaryService;
import com.igodating.service.RecommendationService;
import com.igodating.utils.UserUtils;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RecommendationServiceImpl implements RecommendationService {

    private static final Double MIN_DIST = 0.0;

    private static final Double MAX_DIST = 1.0;

    private static final Integer GAMMA = 3;

    private static final String WITH_DEFINING_QUESTIONARY = """
            WITH defining_questionary as (
            select q.id as defining_questionary_id,
            q.semantic_vector as semantic_vector,
            q.factor_vector as factor_vector
            from questionary q
            where q.id = %s
            limit 1
            )
            """;

    // The distance to an empty vector is NaN: nothing in common to go by, so it counts as the farthest.
    private static final String SQL_SEMANTIC_DISTANCE = "(1.0 - (coalesce(nullif(q.semantic_vector <=> (select semantic_vector from defining_questionary limit 1), 'NaN'), " + MAX_DIST + ") - " + MIN_DIST + ")/(" + MAX_DIST + " - " + MIN_DIST + "))";

    private static final String SQL_FACTOR_DISTANCE = "(1.0 - (coalesce(nullif(q.factor_vector <=> (select factor_vector from defining_questionary limit 1), 'NaN'), " + MAX_DIST + ") - " + MIN_DIST + ")/(" + MAX_DIST + " - " + MIN_DIST + "))";

    private static final String SQL_SELECT = "select q.id as questionary_id," +
            "q.name as name," +
            "q.user_id as user_id," +
            "(%s * " + SQL_SEMANTIC_DISTANCE + ") + (%s * " + SQL_FACTOR_DISTANCE + ") as score" +
            " from questionary q ";

    // Each filter is matched by an answer of its own: one answer row can't satisfy questions it doesn't belong to.
    private static final String ANSWER_MATCHES = """
            and exists (select 1 from answer a where a.questionary_id = q.id and %s)
            """;

    private static final String ANSWER_VALUE_CHOICE_IN = """
            a.question_id = %s and a.chosen_options_keys @> %s::varchar(2)[]
            """;

    private static final String ANSWER_VALUE_NUMERIC_BETWEEN = """
            a.question_id = %s and a.numeric_value between %s and %s
            """;

    private static final String ANSWER_VALUE_NUMERIC_FROM = """
            a.question_id = %s and a.numeric_value >= %s
            """;

    private static final String ANSWER_VALUE_NUMERIC_TO = """
            a.question_id = %s and a.numeric_value <= %s
            """;

    // Until its vectors are calculated, a questionary has nothing to be matched by.
    private static final String WHERE_CLAUSE = """
            where q.user_id <> %s and q.status = 'PUBLISHED' and q.vectors_initialized
            """;

    private static final String ORDER_BY_SCORE = "order by score DESC";

    private final QuestionaryService questionaryService;

    @PersistenceContext
    private EntityManager em;

    @Override
    @Transactional(readOnly = true)
    public Slice<RecommendationView> getRecommendations(RecommendationsRequest request) {
        Questionary questionary = questionaryService.getModelById(request.questionaryId());
        if (!Objects.equals(questionary.getUserId(), UserUtils.getCurrentUserId())) {
            throw new ValidationException("Юзер не имеет права на подбор по анкете %s".formatted(request.questionaryId()));
        }
        QuestionaryType type = questionary.getType();

        Map<Long, Question> questionsByFilterId = type.getQuestionBlocks().stream()
                .flatMap(q -> q.getQuestions().stream())
                .filter(q -> q.getFilter() != null)
                .collect(Collectors.toMap(q -> q.getFilter().getId(), q -> q));

        List<String> predicates = new ArrayList<>();
        if (request.filters() != null) {
            for (RecommendationsFilter recommendationsFilter : request.filters()) {
                Question question = questionsByFilterId.get(recommendationsFilter.filterId());
                if (question != null) {
                    validateOptionValues(question, recommendationsFilter.optionValues());
                    fillPredicates(question.getFilter().getType(), predicates, question.getId(), recommendationsFilter.optionValues(), recommendationsFilter.valueFrom(), recommendationsFilter.valueTo());
                }
            }
        }
        // Hidden filters always apply, whatever the client sends.
        for (Question question : questionsByFilterId.values()) {
            QuestionaryFilter filter = question.getFilter();
            if (!filter.getIsPublic()) {
                fillPredicates(filter.getType(), predicates, question.getId(), filter.getDefaultOptionsInSetKeys(), filter.getDefaultNumericValueFrom(), filter.getDefaultNumericValueTo());
            }
        }

        // A type may have no free-form or no choice questions; the side it does have then decides the whole score.
        double semanticPart = isFilled(questionary.getSemanticVector()) ? type.getSemanticLambdaPart() : 0;
        double factorPart = isFilled(questionary.getFactorVector()) ? type.getFactorLambdaPart() : 0;
        double total = semanticPart + factorPart;
        if (total > 0) {
            semanticPart /= total;
            factorPart /= total;
        }

        String sql = WITH_DEFINING_QUESTIONARY.formatted(request.questionaryId());
        sql += SQL_SELECT.formatted(semanticPart, factorPart);
        sql += WHERE_CLAUSE.formatted(questionary.getUserId());
        for (String predicate : predicates) {
            sql += ANSWER_MATCHES.formatted(predicate);
        }
        sql += ORDER_BY_SCORE;

        int extraLimit = request.limit() + 1;

        var query = em.createNativeQuery(sql, Object[].class);
        query.setMaxResults(extraLimit);
        query.setFirstResult(request.offset());

        List<RecommendationView> resultList = query.getResultStream().map(
                rs -> build((Object[]) rs)
        ).toList();
        // The extra row only tells whether there is a next page; it belongs to that page.
        boolean hasNext = resultList.size() > request.limit();
        List<RecommendationView> content = hasNext ? resultList.subList(0, request.limit()) : resultList;

        return new SliceImpl<>(content, content.isEmpty() ? Pageable.unpaged() : Pageable.ofSize(content.size()), hasNext);
    }

    private boolean isFilled(double[] vector) {
        return vector != null && Arrays.stream(vector).anyMatch(v -> v != 0);
    }

    private void validateOptionValues(Question question, String[] optionValues) {
        if (optionValues == null) {
            return;
        }
        Set<String> optionKeys = question.getAnswerOptions().stream().map(AnswerOption::getKey).collect(Collectors.toSet());
        for (String optionValue : optionValues) {
            if (!optionKeys.contains(optionValue)) {
                throw new ValidationException("Опция с ключом %s не представлена в вопросе %s".formatted(optionValue, question.getId()));
            }
        }
    }

    private void fillPredicates(FilterType type, List<String> predicates, Long questionId, String[] optionValues, Float valueFrom, Float valueTo) {
        if (type.equals(FilterType.VALUE_IN_RANGE)) {
            if (valueFrom != null && valueTo != null) {
                predicates.add(ANSWER_VALUE_NUMERIC_BETWEEN.formatted(questionId, valueFrom, valueTo));
            } else if (valueFrom != null) {
                predicates.add(ANSWER_VALUE_NUMERIC_FROM.formatted(questionId, valueFrom));
            } else if (valueTo != null) {
                predicates.add(ANSWER_VALUE_NUMERIC_TO.formatted(questionId, valueTo));
            }
        }
        if (type.equals(FilterType.CHOICE_IN_SET) && optionValues != null && optionValues.length > 0) {
            predicates.add(ANSWER_VALUE_CHOICE_IN.formatted(questionId, "array[" + Arrays.stream(optionValues)
                    .map(v -> "'" + v.replace("'", "''") + "'")
                    .collect(Collectors.joining(","))  + "]"));
        }
    }

    private RecommendationView build(Object[] record) {
        Long questionaryId = (Long) record[0];
        String name = (String) record[1];
        Long userId = (Long) record[2];
        Double score = distToPercent((Double) record[3]);

        return new RecommendationView(questionaryId, name, userId, score);
    }

    private Double distToPercent(Double score) {
//        double similarity = 1 - score;
//        return Math.pow(similarity, GAMMA) * 100;
        return Math.pow(score, GAMMA) * 100;
    }
}
