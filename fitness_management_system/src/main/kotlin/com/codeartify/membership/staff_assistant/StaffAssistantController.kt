package com.codeartify.membership.staff_assistant

import com.codeartify.membership.Language
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.bind.annotation.RequestHeader

@RestController
@RequestMapping("/api/staff-assistant")
class StaffAssistantController(
    private val agent: KoogMembershipStaffAgent,
    private val readService: MembershipStaffReadService,
    private val validator: MembershipProposalValidator
) {
    @PostMapping("/conversations/{conversationId}/messages")
    suspend fun sendMessage(
        @RequestHeader("Accept-Language", required = false) language: String?,
        @PathVariable conversationId: String,
        @RequestBody request: StaffAssistantMessageRequest
    ): ResponseEntity<StaffAssistantMessageResponse> {
        val locale = Language.from(language)
        val run = agent.run(request.message, locale)
        val membership = readService.membershipSnapshot(run.draft.membershipId)
        val evidence = readService.evidenceReferences(run.draft.membershipId)
        val assessment = validator.validate(run.draft, membership, evidence, locale)

        return ResponseEntity.ok(
            StaffAssistantMessageResponse(
                conversationId = conversationId,
                assessment = assessment,
                trace = run.trace
            )
        )
    }
}
