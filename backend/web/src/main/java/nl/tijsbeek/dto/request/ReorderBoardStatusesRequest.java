package nl.tijsbeek.dto.request;

import java.util.List;

public record ReorderBoardStatusesRequest(List<Long> statusIds) {
}
