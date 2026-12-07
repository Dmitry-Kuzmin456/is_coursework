package ru.remkomstroy.api.mapper;

import ru.remkomstroy.api.dto.AcceptanceHttp;
import ru.remkomstroy.api.dto.AuthHttp;
import ru.remkomstroy.api.dto.BidHttp;
import ru.remkomstroy.api.dto.CatalogHttp;
import ru.remkomstroy.api.dto.ChangeRequestHttp;
import ru.remkomstroy.api.dto.MonitoringHttp;
import ru.remkomstroy.api.dto.PlanHttp;
import ru.remkomstroy.api.dto.RepairHttp;
import ru.remkomstroy.api.dto.TenderHttp;
import ru.remkomstroy.api.dto.WorkJournalHttp;
import ru.remkomstroy.service.interfaces.AuthService;
import ru.remkomstroy.service.interfaces.CatalogService;
import ru.remkomstroy.service.interfaces.ChangeRequestService;
import ru.remkomstroy.service.interfaces.MonitoringService;
import ru.remkomstroy.service.interfaces.RepairService;
import ru.remkomstroy.service.interfaces.TenderService;
import ru.remkomstroy.service.interfaces.WorkJournalService;
import ru.remkomstroy.service.model.AcceptanceSummary;
import ru.remkomstroy.service.model.ChangeRequestView;
import ru.remkomstroy.service.model.Plan;
import ru.remkomstroy.service.model.ReadyWork;
import ru.remkomstroy.service.model.TenderInvitation;
import ru.remkomstroy.service.support.BidRanking;
import ru.remkomstroy.service.support.Inputs;
import ru.remkomstroy.service.support.WorkflowException;

import java.util.Base64;
import java.util.Map;
import java.util.stream.Collectors;

public final class HttpMapper {
    private HttpMapper() {}

    public static AcceptanceHttp.AcceptanceResponse toResponse(AcceptanceSummary input) {
        return new AcceptanceHttp.AcceptanceResponse(
                input.projectId(),
                input.versionNo(),
                input.acceptedCount(),
                input.remainingCount(),
                input.readyToClose(),
                input.unlockedWorks());
    }

    public static AuthService.Registration toCommand(AuthHttp.RegistrationRequest input) {
        return input == null
                ? null
                : new AuthService.Registration(input.fullName(), input.email(), input.password());
    }

    public static AuthHttp.SessionResponse toResponse(AuthService.Session input) {
        return new AuthHttp.SessionResponse(
                input.accessToken(), input.tokenType(), input.idleTimeoutSeconds());
    }

    public static CatalogService.Facility toCommand(CatalogHttp.FacilityRequest input) {
        return input == null
                ? null
                : new CatalogService.Facility(input.name(), input.kind(), input.address());
    }

    public static CatalogService.Element toCommand(CatalogHttp.ElementRequest input) {
        return input == null
                ? null
                : new CatalogService.Element(
                        input.name(), input.kind(), input.parentId(), input.location());
    }

    public static CatalogService.Contractor toCommand(CatalogHttp.ContractorRequest input) {
        return input == null
                ? null
                : new CatalogService.Contractor(
                        input.name(),
                        input.status(),
                        input.workTypeIds(),
                        input.representativeId());
    }

    public static CatalogService.Rule toCommand(CatalogHttp.RuleRequest input) {
        return input == null
                ? null
                : new CatalogService.Rule(
                        input.triggerTypeId(), input.requiredTypeId(), input.position());
    }

    public static CatalogHttp.ItemResponse toResponse(CatalogService.Item input) {
        return new CatalogHttp.ItemResponse(input.id(), input.name());
    }

    public static CatalogHttp.ElementResponse toResponse(CatalogService.ElementView input) {
        return new CatalogHttp.ElementResponse(
                input.id(), input.name(), input.facilityId(), input.parentId());
    }

    public static ChangeRequestService.Defect toCommand(ChangeRequestHttp.DefectRequest input) {
        return input == null
                ? null
                : new ChangeRequestService.Defect(
                        input.description(),
                        input.elementId(),
                        input.volume(),
                        input.blocksWork(),
                        input.photoIds());
    }

    public static ChangeRequestService.Decision toCommand(ChangeRequestHttp.DecisionRequest input) {
        return input == null
                ? null
                : new ChangeRequestService.Decision(input.decision(), input.explanation());
    }

    public static ChangeRequestService.Publish toCommand(ChangeRequestHttp.PublishRequest input) {
        return input == null
                ? null
                : new ChangeRequestService.Publish(
                        input.workTypeId(),
                        input.name(),
                        input.estimatedDays(),
                        input.volume(),
                        input.tenderDeadline());
    }

    public static ChangeRequestHttp.PublishedResponse toResponse(
            ChangeRequestService.Published input) {
        return new ChangeRequestHttp.PublishedResponse(
                input.version(),
                input.addedWorkId(),
                input.contractorId(),
                input.openedTenders(),
                toResponse(input.schedule()));
    }

    public static ChangeRequestHttp.ChangeResponse toResponse(ChangeRequestView input) {
        return new ChangeRequestHttp.ChangeResponse(
                input.id(),
                input.projectId(),
                input.sourceWorkId(),
                input.workCode(),
                input.elementId(),
                input.authorId(),
                input.description(),
                input.status(),
                input.explanation(),
                input.proposedVolume(),
                input.blocksSourceWork(),
                input.expertId());
    }

    public static MonitoringHttp.AlertResponse toResponse(MonitoringService.Alert input) {
        return new MonitoringHttp.AlertResponse(
                input.id(),
                input.workId(),
                input.workCode(),
                input.plannedEnd(),
                input.createdAt());
    }

    public static MonitoringHttp.StatusResponse toResponse(MonitoringService.ProjectStatus input) {
        return new MonitoringHttp.StatusResponse(
                input.status(),
                input.version(),
                input.works().stream().map(HttpMapper::toResponse).toList());
    }

    public static MonitoringHttp.ExecutionResponse toResponse(MonitoringService.Execution input) {
        return new MonitoringHttp.ExecutionResponse(
                input.workId(),
                input.workCode(),
                input.status(),
                input.plannedStart(),
                input.plannedEnd(),
                input.startedAt(),
                input.finishedAt());
    }

    public static MonitoringHttp.CompletionResponse toResponse(MonitoringService.Completion input) {
        return new MonitoringHttp.CompletionResponse(
                input.warranties().stream().map(HttpMapper::toResponse).toList(),
                input.contractorHistory().entrySet().stream()
                        .collect(
                                Collectors.toMap(
                                        Map.Entry::getKey, entry -> toResponse(entry.getValue()))));
    }

    public static MonitoringHttp.WarrantyResponse toResponse(MonitoringService.Warranty input) {
        return new MonitoringHttp.WarrantyResponse(
                input.workId(),
                input.workCode(),
                input.contractorId(),
                input.acceptedOn(),
                input.warrantyUntil(),
                input.late());
    }

    public static RepairService.Request toCommand(RepairHttp.CreateProjectRequest input) {
        return input == null
                ? null
                : new RepairService.Request(
                        input.name(),
                        input.defect(),
                        input.priority(),
                        input.elementId(),
                        input.workTypeId(),
                        input.volume(),
                        input.estimatedDays(),
                        input.requestedFinishOn());
    }

    public static RepairHttp.ProjectPlanResponse toResponse(RepairService.ProjectPlan input) {
        return new RepairHttp.ProjectPlanResponse(
                input.projectId(),
                input.version(),
                toResponse(input.graph()),
                toResponse(input.schedule()));
    }

    public static RepairHttp.ReadyWorkResponse toResponse(ReadyWork input) {
        return new RepairHttp.ReadyWorkResponse(
                input.id(), input.workCode(), input.name(), input.versionNo());
    }

    public static TenderService.Create toCommand(TenderHttp.CreateTenderRequest input) {
        return input == null
                ? null
                : new TenderService.Create(input.name(), input.workIds(), input.deadline());
    }

    public static TenderService.InvitationResponse toCommand(TenderHttp.InvitationRequest input) {
        return input == null
                ? null
                : new TenderService.InvitationResponse(input.accepted(), input.reason());
    }

    public static TenderService.Offer toCommand(TenderHttp.OfferRequest input) {
        return input == null
                ? null
                : new TenderService.Offer(
                        input.price(),
                        input.durationDays(),
                        input.startDate(),
                        input.warrantyMonths());
    }

    public static TenderHttp.TenderResponse toResponse(TenderService.Opened input) {
        return new TenderHttp.TenderResponse(input.tenderId(), input.invitationCount());
    }

    public static TenderHttp.RankingResponse toResponse(TenderService.Ranking input) {
        return new TenderHttp.RankingResponse(
                input.runId(), input.results().stream().map(HttpMapper::toResponse).toList());
    }

    public static TenderHttp.InvitationResponse toResponse(TenderInvitation input) {
        return new TenderHttp.InvitationResponse(
                input.tenderId(), input.name(), input.deadline(), input.status(), input.reason());
    }

    public static TenderHttp.AwardResponse toResponse(TenderService.AwardPreview input) {
        return new TenderHttp.AwardResponse(input.price(), toResponse(input.schedule()));
    }

    public static WorkJournalService.Entry toCommand(WorkJournalHttp.EntryRequest input) {
        return input == null
                ? null
                : new WorkJournalService.Entry(
                        input.performedOn(),
                        input.description(),
                        input.completedVolume(),
                        input.materials());
    }

    public static WorkJournalService.Upload toCommand(WorkJournalHttp.UploadRequest input) {
        if (input == null) {
            return null;
        }
        String encoded = Inputs.text(input.base64(), 27_962_028);
        try {
            return new WorkJournalService.Upload(
                    input.kind(),
                    input.fileName(),
                    input.mediaType(),
                    Base64.getDecoder().decode(encoded));
        } catch (IllegalArgumentException ex) {
            throw new WorkflowException(
                    WorkflowException.Kind.INVALID_INPUT, "Вложение должно быть в формате Base64");
        }
    }

    public static WorkJournalHttp.JournalResponse toResponse(WorkJournalService.Journal input) {
        return new WorkJournalHttp.JournalResponse(
                input.entries().stream().map(HttpMapper::toResponse).toList(),
                input.evidence().stream().map(HttpMapper::toResponse).toList());
    }

    public static WorkJournalHttp.EntryResponse toResponse(WorkJournalService.JournalEntry input) {
        return new WorkJournalHttp.EntryResponse(
                input.id(),
                input.performedOn(),
                input.description(),
                input.volume(),
                input.materials());
    }

    public static WorkJournalHttp.EvidenceResponse toResponse(WorkJournalService.Evidence input) {
        return new WorkJournalHttp.EvidenceResponse(
                input.id(), input.kind(), input.fileName(), input.mediaType());
    }

    public static PlanHttp.Graph toResponse(Plan input) {
        return new PlanHttp.Graph(
                input.works().stream().map(HttpMapper::toResponse).toList(),
                input.dependencies().stream().map(HttpMapper::toResponse).toList());
    }

    public static PlanHttp.Work toResponse(Plan.Work input) {
        return new PlanHttp.Work(
                input.id(),
                input.code(),
                input.name(),
                input.typeId(),
                input.elementId(),
                input.volume(),
                input.estimatedDays(),
                input.status(),
                input.contractorId());
    }

    public static PlanHttp.Edge toResponse(Plan.Edge input) {
        return new PlanHttp.Edge(input.before(), input.after());
    }

    public static PlanHttp.Slot toResponse(Plan.Slot input) {
        return new PlanHttp.Slot(
                input.workId(), input.workCode(), input.start(), input.endExclusive());
    }

    public static PlanHttp.Schedule toResponse(Plan.Schedule input) {
        return new PlanHttp.Schedule(
                input.slots().stream().map(HttpMapper::toResponse).toList(),
                input.criticalPath(),
                input.finishExclusive());
    }

    public static BidHttp.RankedBid toResponse(BidRanking.Result input) {
        return new BidHttp.RankedBid(input.rank(), input.score(), toResponse(input.input()));
    }

    public static BidHttp.RankingInput toResponse(BidRanking.Input input) {
        return new BidHttp.RankingInput(
                toResponse(input.offer()), input.contractorId(), toResponse(input.history()));
    }

    public static BidHttp.Offer toResponse(BidRanking.Offer input) {
        return new BidHttp.Offer(
                input.bidId(),
                input.company(),
                input.price(),
                input.durationDays(),
                input.startDate(),
                input.warrantyMonths());
    }

    public static BidHttp.History toResponse(BidRanking.History input) {
        return new BidHttp.History(input.late(), input.reworks(), input.warrantyClaims());
    }
}
