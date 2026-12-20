package io.github.xxfast.t3code.protocol

import io.github.xxfast.t3code.protocol.generated.ScheduledTask
import io.github.xxfast.t3code.protocol.generated.ScheduledTaskListResult
import io.github.xxfast.t3code.protocol.generated.ServerProvider
import kotlin.test.Test
import kotlin.test.assertEquals

/** Upstream's `ForwardCompatibleArray` drops the elements it can't decode, not the payload. */
class ForwardCompatibleListTest {
  private val task: String = """
    {"id":"sched_1","title":"Triage","prompt":"Label new issues.","enabled":true,
     "schedule":{"type":"interval","everyMs":1800000},"projectId":"prj_1","threadId":null,
     "workspaceStrategy":{"type":"root"},"modelSelection":{"instanceId":"codex","model":"gpt-5"},
     "runtimeMode":"approval-required","interactionMode":"default","createdBy":"user",
     "creationSource":"web","createdAt":"2026-10-20T09:00:00.000Z",
     "updatedAt":"2026-10-26T09:00:00.000Z","nextRunAt":null,"lastRunAt":null,
     "lastRunStatus":"never","lastRunError":null,"runCount":0}
  """

  @Test
  fun unknownElementIsDroppedFromTheList() {
    val json = """{"tasks":[$task,{"id":"sched_2","hologram":{"color":"teal"}},null,$task]}"""
    val result: ScheduledTaskListResult =
      T3Json.decodeFromString(ScheduledTaskListResult.serializer(), json)
    assertEquals(listOf("sched_1", "sched_1"), result.tasks.map(ScheduledTask::id))
  }

  @Test
  fun listOfLiteralsDropsWhatIsNotAString() {
    val json = """
      {"instanceId":"codex","driver":"codex","enabled":true,"installed":true,
       "version":null,"status":"ready","auth":{"status":"authenticated"},
       "checkedAt":"2026-10-20T09:00:00.000Z","models":[],"slashCommands":[],"skills":[],
       "supportedRuntimeModes":["full-access",{"mode":"future"},"approval-required"]}
    """
    val provider: ServerProvider = T3Json.decodeFromString(ServerProvider.serializer(), json)
    assertEquals(listOf("full-access", "approval-required"), provider.supportedRuntimeModes)
  }

  @Test
  fun encodesAsAPlainArray() {
    val json = """{"tasks":[$task]}"""
    val result: ScheduledTaskListResult =
      T3Json.decodeFromString(ScheduledTaskListResult.serializer(), json)
    val encoded: String = T3Json.encodeToString(ScheduledTaskListResult.serializer(), result)
    assertEquals(result, T3Json.decodeFromString(ScheduledTaskListResult.serializer(), encoded))
  }
}
