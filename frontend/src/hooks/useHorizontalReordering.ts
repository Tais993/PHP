import {type DragEvent, useState} from 'react';
import {allowMoveDrop, leftDropTarget} from './dragAndDrop.ts';

type DropTarget = { id: number; side: 'before' | 'after' };

function getDropTarget(event: DragEvent<HTMLElement>, id: number): DropTarget {
    const bounds = event.currentTarget.getBoundingClientRect();
    return {id, side: event.clientX < bounds.left + bounds.width / 2 ? 'before' : 'after'};
}

export function useHorizontalReordering(
    ids: number[],
    dragType: string,
    reorder: (ids: number[]) => Promise<unknown>,
    disabled: boolean,
) {
    const [draggedId, setDraggedId] = useState<number | null>(null);
    const [dropTarget, setDropTarget] = useState<DropTarget | null>(null);

    function startDrag(event: DragEvent<HTMLElement>, id: number) {
        event.dataTransfer.clearData();
        event.dataTransfer.setData(dragType, String(id));
        event.dataTransfer.effectAllowed = 'move';
        setDraggedId(id);
    }

    function endDrag() {
        setDraggedId(null);
        setDropTarget(null);
    }

    function canDrop(event: DragEvent<HTMLElement>, targetId: number) {
        return !disabled && draggedId !== null && draggedId !== targetId
            && event.dataTransfer.types.includes(dragType)
            && ids.includes(draggedId) && ids.includes(targetId);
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
        if (draggedId === null || !canDrop(event, targetId)
            || event.dataTransfer.getData(dragType) !== String(draggedId)) return;
        event.preventDefault();
        const target = getDropTarget(event, targetId);
        endDrag();

        const reordered = ids.filter(id => id !== draggedId);
        const targetIndex = reordered.indexOf(targetId);
        reordered.splice(targetIndex + (target.side === 'after' ? 1 : 0), 0, draggedId);
        if (reordered.some((id, index) => id !== ids[index])) {
            await reorder(reordered);
        }
    }

    return {draggedId, dropTarget, startDrag, endDrag, dragOver, dragLeave, drop};
}
