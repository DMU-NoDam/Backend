package NoDam.Demo.plan.behaviour.service;

import NoDam.Demo.common.excetion.CustomException;
import NoDam.Demo.common.excetion.ErrorCode;
import NoDam.Demo.plan.behaviour.domain.Behaviour;
import NoDam.Demo.plan.behaviour.domain.PreviousBehaviours;
import NoDam.Demo.plan.behaviour.port.BehaviourDBPort;
import NoDam.Demo.plan.domain.DatePlan;
import NoDam.Demo.plan.event.PlacePlanUpdatedEvent;
import NoDam.Demo.plan.repository.DatePlanDBPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/*
    BehaviourService 단위 test (port, TransactionTemplate, EventPublisher, Behaviour mock)

    trySave 흐름 : while { select -> rebase -> validate -> apply -> insert }
    insert 에서 (datePlanId, version) unique 충돌(DataIntegrityViolationException)이 나면
    rollback 후 select 부터 다시 시도하는 CAS 재시도를 검증한다
    TransactionTemplate은 callback을 mock TransactionStatus로 그대로 실행하도록 stub 한다
 */
@ExtendWith(MockitoExtension.class)
class BehaviourServiceTest {

    private static final Long DATE_PLAN_ID = 1L;
    private static final Long LOCAL_VERSION = 3L;

    @Mock
    private BehaviourDBPort behaviourDBPort;

    @Mock
    private DatePlanDBPort datePlanDBPort;

    @Mock
    private TransactionTemplate transactionTemplate;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private BehaviourService behaviourService;

    @Mock
    private TransactionStatus transactionStatus;

    @Mock
    private DatePlan datePlan;

    @Mock
    private Behaviour behaviour;

    @Mock
    private PreviousBehaviours previousBehaviours;

    @BeforeEach
    void setUp() {
        when(transactionTemplate.execute(any())).thenAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction(transactionStatus);
        });
        when(datePlanDBPort.latestDatePlan(DATE_PLAN_ID)).thenReturn(Optional.of(datePlan));
    }

    @Nested
    @DisplayName("저장 성공")
    class Success {

        @Test
        @DisplayName("trySave : rebase -> validate -> apply 후 db version으로 저장한다")
        void trySave() {
            when(behaviourDBPort.findPreviousBehaviours(DATE_PLAN_ID, LOCAL_VERSION)).thenReturn(previousBehaviours);
            when(previousBehaviours.getLatestVersion()).thenReturn(5L);

            behaviourService.trySave(DATE_PLAN_ID, LOCAL_VERSION, behaviour);

            InOrder order = inOrder(behaviour, behaviourDBPort, datePlanDBPort);
            order.verify(behaviour).rebase(datePlan, previousBehaviours);
            order.verify(behaviour).validate(datePlan);
            order.verify(behaviour).apply(datePlan);
            order.verify(behaviourDBPort).saveBehaviourHistory(DATE_PLAN_ID, 5L, behaviour);
            order.verify(datePlanDBPort).saveDatePlan(datePlan);
            verify(transactionStatus, never()).setRollbackOnly();
        }

        @Test
        @DisplayName("trySave : 저장 성공 후 datePlanId로 PlacePlanUpdatedEvent를 발행한다")
        void publishEvent() {
            when(behaviourDBPort.findPreviousBehaviours(DATE_PLAN_ID, LOCAL_VERSION)).thenReturn(previousBehaviours);
            when(previousBehaviours.getLatestVersion()).thenReturn(LOCAL_VERSION);

            behaviourService.trySave(DATE_PLAN_ID, LOCAL_VERSION, behaviour);

            ArgumentCaptor<PlacePlanUpdatedEvent> captor = ArgumentCaptor.forClass(PlacePlanUpdatedEvent.class);
            verify(eventPublisher).publishEvent(captor.capture());
            assertEquals(DATE_PLAN_ID, captor.getValue().getDatePlanId());
        }
    }

    @Nested
    @DisplayName("CAS 재시도")
    class Retry {

        @Test
        @DisplayName("trySave : version 충돌이면 rollback 후 다시 읽은 최신 version으로 재시도한다")
        void retryOnConflict() {
            PreviousBehaviours latestBehaviours = mock(PreviousBehaviours.class);
            when(behaviourDBPort.findPreviousBehaviours(DATE_PLAN_ID, LOCAL_VERSION))
                    .thenReturn(previousBehaviours)
                    .thenReturn(latestBehaviours);
            when(previousBehaviours.getLatestVersion()).thenReturn(5L);
            when(latestBehaviours.getLatestVersion()).thenReturn(6L);
            doThrow(new DataIntegrityViolationException("duplicate version"))
                    .when(behaviourDBPort).saveBehaviourHistory(DATE_PLAN_ID, 5L, behaviour);

            behaviourService.trySave(DATE_PLAN_ID, LOCAL_VERSION, behaviour);

            verify(transactionStatus).setRollbackOnly();
            verify(datePlanDBPort, times(2)).latestDatePlan(DATE_PLAN_ID);
            verify(behaviour).rebase(datePlan, previousBehaviours);
            verify(behaviour).rebase(datePlan, latestBehaviours);
            verify(behaviourDBPort).saveBehaviourHistory(DATE_PLAN_ID, 5L, behaviour);
            verify(behaviourDBPort).saveBehaviourHistory(DATE_PLAN_ID, 6L, behaviour);
            verify(datePlanDBPort, times(1)).saveDatePlan(datePlan); // 충돌한 시도에서는 DatePlan을 저장하지 않는다
            verify(eventPublisher, times(1)).publishEvent(any(PlacePlanUpdatedEvent.class));
        }
    }

    @Nested
    @DisplayName("저장 실패")
    class Fail {

        @Test
        @DisplayName("trySave : rebase 중 같은 동작이 선행되었으면 CONFLICT, 저장/이벤트 없음")
        void rebaseConflict() {
            when(behaviourDBPort.findPreviousBehaviours(DATE_PLAN_ID, LOCAL_VERSION)).thenReturn(previousBehaviours);
            when(previousBehaviours.getLatestVersion()).thenReturn(5L);
            doThrow(new CustomException(ErrorCode.CONFLICT))
                    .when(behaviour).rebase(datePlan, previousBehaviours);

            CustomException exception = assertThrows(CustomException.class,
                    () -> behaviourService.trySave(DATE_PLAN_ID, LOCAL_VERSION, behaviour));

            assertEquals(ErrorCode.CONFLICT, exception.errorCode);
            verify(behaviour, never()).apply(any());
            verify(behaviourDBPort, never()).saveBehaviourHistory(any(), anyLong(), any());
            verify(eventPublisher, never()).publishEvent(any(Object.class));
        }

        @Test
        @DisplayName("trySave : validate 실패 시 apply/저장 없이 예외를 그대로 던진다")
        void validateFail() {
            when(behaviourDBPort.findPreviousBehaviours(DATE_PLAN_ID, LOCAL_VERSION)).thenReturn(previousBehaviours);
            when(previousBehaviours.getLatestVersion()).thenReturn(5L);
            doThrow(new CustomException(ErrorCode.BAD_REQUEST)).when(behaviour).validate(datePlan);

            CustomException exception = assertThrows(CustomException.class,
                    () -> behaviourService.trySave(DATE_PLAN_ID, LOCAL_VERSION, behaviour));

            assertEquals(ErrorCode.BAD_REQUEST, exception.errorCode);
            verify(behaviour, never()).apply(any());
            verify(datePlanDBPort, never()).saveDatePlan(any());
        }
    }

}
