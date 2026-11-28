package nl.tijsbeek.dto.request;

import java.util.List;

public record ReorderBoardViewsRequest(List<Long> viewIds) {
}
