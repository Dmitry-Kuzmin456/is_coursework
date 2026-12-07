package ru.remkomstroy.api;

import ru.remkomstroy.model.Plan;
import ru.remkomstroy.model.WorkflowException;
import ru.remkomstroy.schema.Acceptance_schema;
import ru.remkomstroy.schema.Auth_schema;
import ru.remkomstroy.schema.Bid_schema;
import ru.remkomstroy.schema.Catalog_schema;
import ru.remkomstroy.schema.ChangeRequest_schema;
import ru.remkomstroy.schema.Monitoring_schema;
import ru.remkomstroy.schema.Plan_schema;
import ru.remkomstroy.schema.Repair_schema;
import ru.remkomstroy.schema.Tender_schema;
import ru.remkomstroy.schema.WorkJournal_schema;
import ru.remkomstroy.service.acceptance.AcceptanceService.AcceptanceSummary;
import ru.remkomstroy.service.auth.AuthService;
import ru.remkomstroy.service.catalog.CatalogService;
import ru.remkomstroy.service.journal.WorkJournalService;
import ru.remkomstroy.service.monitoring.MonitoringService;
import ru.remkomstroy.service.plan.ChangeRequestService;
import ru.remkomstroy.service.plan.ChangeRequestService.ChangeRequestView;
import ru.remkomstroy.service.plan.RepairService;
import ru.remkomstroy.service.plan.RepairService.ReadyWork;
import ru.remkomstroy.service.tender.BidRanking;
import ru.remkomstroy.service.tender.TenderService;
import ru.remkomstroy.service.tender.TenderService.TenderInvitation;
import ru.remkomstroy.service.validation.Inputs;

import java.util.Base64;
import java.util.Map;
import java.util.stream.Collectors;

public final class HttpMapper {
    private HttpMapper() {}

    public static Acceptance_schema.AcceptanceResponse toResponse(AcceptanceSummary input) {
        return new Acceptance_schema.AcceptanceResponse(
                input.projectId(),
                input.versionNo(),
                input.acceptedCount(),
                input.remainingCount(),
                input.readyToClose(),
                input.unlockedWorks());
    }

    public static AuthService.Registration toCommand(Auth_schema.RegistrationRequest input) {
        return input == null
                ? null
                : new AuthService.Registration(input.fullName(), input.email(), input.password());
    }

    public static Auth_schema.SessionResponse toResponse(AuthService.Session input) {
        return new Auth_schema.SessionResponse(
                input.accessToken(), input.tokenType(), input.idleTimeoutSeconds());
    }

    public static CatalogService.Facility toCommand(Catalog_schema.FacilityRequest input) {
        return input == null
                ? null
                : new CatalogService.Facility(input.name(), input.kind(), input.address());
    }

    public static CatalogService.Element toCommand(Catalog_schema.ElementRequest input) {
        return input == null
                ? null
                : new CatalogService.Element(
                        input.name(), input.kind(), input.parentId(), input.location());
    }

    public static CatalogService.Contractor toCommand(Catalog_schema.ContractorRequest input) {
        return input == null
                ? null
                : new CatalogService.Contractor(
                        input.name(),
                        input.status(),
                        input.workTypeIds(),
                        input.representativeId());
    }

    public static CatalogService.Rule toCommand(Catalog_schema.RuleRequest input) {
        return input == null
                ? null
                : new CatalogService.Rule(
                        input.triggerTypeId(), input.requiredTypeId(), input.position());
    }

    public static Catalog_schema.ItemResponse toResponse(CatalogService.Item input) {
        return new Catalog_schema.ItemResponse(input.id(), input.name());
    }

    public static Catalog_schema.ElementResponse toResponse(CatalogService.ElementView input) {
        return new Catalog_schema.ElementResponse(
                input.id(), input.name(), input.facilityId(), input.parentId());
    }

    public static ChangeRequestService.Defect toCommand(ChangeRequest_schema.DefectRequest input) {
        return input == null
                ? null
                : new ChangeRequestService.Defect(
                        input.description(),
                        input.elementId(),
                        input.volume(),
                        input.blocksWork(),
                        input.photoIds());
    }

    public static ChangeRequestService.Decision toCommand(
            ChangeRequest_schema.DecisionRequest input) {
        return input == null
                ? null
                : new ChangeRequestService.Decision(input.decision(), input.explanation());
    }

    public static ChangeRequestService.Publish toCommand(
            ChangeRequest_schema.PublishRequest input) {
        return input == null
                ? null
                : new ChangeRequestService.Publish(
                        input.workTypeId(),
                        input.name(),
                        input.estimatedDays(),
                        input.volume(),
                        input.tenderDeadline());
    }

    public static ChangeRequest_schema.PublishedResponse toResponse(
            ChangeRequestService.Published input) {
        return new ChangeRequest_schema.PublishedResponse(
                input.version(),
                input.addedWorkId(),
                input.contractorId(),
                input.openedTenders(),
                toResponse(input.schedule()));
    }

    public static ChangeRequest_schema.ChangeResponse toResponse(ChangeRequestView input) {
        return new ChangeRequest_schema.ChangeResponse(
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

    public static Monitoring_schema.AlertResponse toResponse(MonitoringService.Alert input) {
        return new Monitoring_schema.AlertResponse(
                input.id(),
                input.workId(),
                input.workCode(),
                input.plannedEnd(),
                input.createdAt());
    }

    public static Monitoring_schema.StatusResponse toResponse(
            MonitoringService.ProjectStatus input) {
        return new Monitoring_schema.StatusResponse(
                input.status(),
                input.version(),
                input.works().stream().map(HttpMapper::toResponse).toList());
    }

    public static Monitoring_schema.ExecutionResponse toResponse(
            MonitoringService.Execution input) {
        return new Monitoring_schema.ExecutionResponse(
                input.workId(),
                input.workCode(),
                input.status(),
                input.plannedStart(),
                input.plannedEnd(),
                input.startedAt(),
                input.finishedAt());
    }

    public static Monitoring_schema.CompletionResponse toResponse(
            MonitoringService.Completion input) {
        return new Monitoring_schema.CompletionResponse(
                input.warranties().stream().map(HttpMapper::toResponse).toList(),
                input.contractorHistory().entrySet().stream()
                        .collect(
                                Collectors.toMap(
                                        Map.Entry::getKey, entry -> toResponse(entry.getValue()))));
    }

    public static Monitoring_schema.WarrantyResponse toResponse(MonitoringService.Warranty input) {
        return new Monitoring_schema.WarrantyResponse(
                input.workId(),
                input.workCode(),
                input.contractorId(),
                input.acceptedOn(),
                input.warrantyUntil(),
                input.late());
    }

    public static RepairService.Request toCommand(Repair_schema.CreateProjectRequest input) {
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

    public static Repair_schema.ProjectPlanResponse toResponse(RepairService.ProjectPlan input) {
        return new Repair_schema.ProjectPlanResponse(
                input.projectId(),
                input.version(),
                toResponse(input.graph()),
                toResponse(input.schedule()));
    }

    public static Repair_schema.ReadyWorkResponse toResponse(ReadyWork input) {
        return new Repair_schema.ReadyWorkResponse(
                input.id(), input.workCode(), input.name(), input.versionNo());
    }

    public static TenderService.Create toCommand(Tender_schema.CreateTenderRequest input) {
        return input == null
                ? null
                : new TenderService.Create(input.name(), input.workIds(), input.deadline());
    }

    public static TenderService.InvitationResponse toCommand(
            Tender_schema.InvitationRequest input) {
        return input == null
                ? null
                : new TenderService.InvitationResponse(input.accepted(), input.reason());
    }

    public static TenderService.Offer toCommand(Tender_schema.OfferRequest input) {
        return input == null
                ? null
                : new TenderService.Offer(
                        input.price(),
                        input.durationDays(),
                        input.startDate(),
                        input.warrantyMonths());
    }

    public static Tender_schema.TenderResponse toResponse(TenderService.Opened input) {
        return new Tender_schema.TenderResponse(input.tenderId(), input.invitationCount());
    }

    public static Tender_schema.RankingResponse toResponse(TenderService.Ranking input) {
        return new Tender_schema.RankingResponse(
                input.runId(), input.results().stream().map(HttpMapper::toResponse).toList());
    }

    public static Tender_schema.InvitationResponse toResponse(TenderInvitation input) {
        return new Tender_schema.InvitationResponse(
                input.tenderId(), input.name(), input.deadline(), input.status(), input.reason());
    }

    public static Tender_schema.AwardResponse toResponse(TenderService.AwardPreview input) {
        return new Tender_schema.AwardResponse(input.price(), toResponse(input.schedule()));
    }

    public static WorkJournalService.Entry toCommand(WorkJournal_schema.EntryRequest input) {
        return input == null
                ? null
                : new WorkJournalService.Entry(
                        input.performedOn(),
                        input.description(),
                        input.completedVolume(),
                        input.materials());
    }

    public static WorkJournalService.Upload toCommand(WorkJournal_schema.UploadRequest input) {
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

    public static WorkJournal_schema.JournalResponse toResponse(WorkJournalService.Journal input) {
        return new WorkJournal_schema.JournalResponse(
                input.entries().stream().map(HttpMapper::toResponse).toList(),
                input.evidence().stream().map(HttpMapper::toResponse).toList());
    }

    public static WorkJournal_schema.EntryResponse toResponse(
            WorkJournalService.JournalEntry input) {
        return new WorkJournal_schema.EntryResponse(
                input.id(),
                input.performedOn(),
                input.description(),
                input.volume(),
                input.materials());
    }

    public static WorkJournal_schema.EvidenceResponse toResponse(
            WorkJournalService.Evidence input) {
        return new WorkJournal_schema.EvidenceResponse(
                input.id(), input.kind(), input.fileName(), input.mediaType());
    }

    public static Plan_schema.Graph toResponse(Plan input) {
        return new Plan_schema.Graph(
                input.works().stream().map(HttpMapper::toResponse).toList(),
                input.dependencies().stream().map(HttpMapper::toResponse).toList());
    }

    public static Plan_schema.Work toResponse(Plan.Work input) {
        return new Plan_schema.Work(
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

    public static Plan_schema.Edge toResponse(Plan.Edge input) {
        return new Plan_schema.Edge(input.before(), input.after());
    }

    public static Plan_schema.Slot toResponse(Plan.Slot input) {
        return new Plan_schema.Slot(
                input.workId(), input.workCode(), input.start(), input.endExclusive());
    }

    public static Plan_schema.Schedule toResponse(Plan.Schedule input) {
        return new Plan_schema.Schedule(
                input.slots().stream().map(HttpMapper::toResponse).toList(),
                input.criticalPath(),
                input.finishExclusive());
    }

    public static Bid_schema.RankedBid toResponse(BidRanking.Result input) {
        return new Bid_schema.RankedBid(input.rank(), input.score(), toResponse(input.input()));
    }

    public static Bid_schema.RankingInput toResponse(BidRanking.Input input) {
        return new Bid_schema.RankingInput(
                toResponse(input.offer()), input.contractorId(), toResponse(input.history()));
    }

    public static Bid_schema.Offer toResponse(BidRanking.Offer input) {
        return new Bid_schema.Offer(
                input.bidId(),
                input.company(),
                input.price(),
                input.durationDays(),
                input.startDate(),
                input.warrantyMonths());
    }

    public static Bid_schema.History toResponse(BidRanking.History input) {
        return new Bid_schema.History(input.late(), input.reworks(), input.warrantyClaims());
    }
}
