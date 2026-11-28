import {type DragEvent, useState} from 'react';
import type {BoardViewData} from '../components/types/BoardViewData.ts';
import {allowMoveDrop, leftDropTarget} from './dragAndDrop.ts';

const viewDragType = 'application/x-board-view-id';

type DropTarget = { id: number; side: 'before' | 'after' };

function getDropTarget(event: DragEvent<HTMLElement>, id: number): DropTarget {
    const bounds = event.currentTarget.getBoundingClientRect();
    return {id, side: event.clientX < bounds.left + bounds.width / 2 ? 'before' : 'after'};
}

export function useViewDragAndDrop(
    views: BoardViewData[],
    reorderViews: (viewIds: number[]) => Promise<boolean>,
    disabled: boolean,
) {
    const [draggedViewId, setDraggedViewId] = useState<number | null>(null);
    const [dropTarget, setDropTarget] = useState<DropTarget | null>(null);

    async function moveView(viewId: number, target: DropTarget) {
        const ids = views.map(({id}) => id);
        if (disabled || viewId === target.id || !ids.includes(viewId)) return;

        const reordered = ids.filter(id => id !== viewId);
        const targetIndex = reordered.indexOf(target.id);
        if (targetIndex === -1) return;

        reordered.splice(targetIndex + (target.side === 'after' ? 1 : 0), 0, viewId);
        if (reordered.some((id, index) => id !== ids[index])) {
            await reorderViews(reordered);
        }
    }

    function startDrag(event: DragEvent<HTMLElement>, viewId: number) {
        event.dataTransfer.clearData();
        event.dataTransfer.setData(viewDragType, String(viewId));
        event.dataTransfer.effectAllowed = 'move';
        setDraggedViewId(viewId);
    }

    function endDrag() {
        setDraggedViewId(null);
        setDropTarget(null);
    }

    function canDrop(event: DragEvent<HTMLElement>, targetId: number) {
        return !disabled && draggedViewId !== null && draggedViewId !== targetId
            && event.dataTransfer.types.includes(viewDragType)
            && views.some(({id}) => id === draggedViewId);
    }

    function dragOver(event: DragEvent<HTMLElement>, targetId: number) {
        if (!canDrop(event, targetId)) return;
        allowMoveDrop(event);
        const target = getDropTarget(event, targetId);
        if (dropTarget?.id !== target.id || dropTarget.side !== target.side) setDropTarget(target);
    }

    function dragLeave(event: DragEvent<HTMLElement>, targetId: number) {
        if (dropTarget?.id === targetId && leftDropTarget(event)) setDropTarget(null);
    }

    async function drop(event: DragEvent<HTMLElement>, targetId: number) {
        if (!canDrop(event, targetId) || event.dataTransfer.getData(viewDragType) !== String(draggedViewId)) return;
        event.preventDefault();
        const target = getDropTarget(event, targetId);
        endDrag();
        await moveView(Number(event.dataTransfer.getData(viewDragType)), target);
    }

    return {draggedViewId, dropTarget, startDrag, endDrag, dragOver, dragLeave, drop};
}
