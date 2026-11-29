import type {DragEvent} from 'react';

export function allowMoveDrop(event: DragEvent<HTMLElement>) {
    event.preventDefault();
    event.dataTransfer.dropEffect = 'move';
}

export function leftDropTarget(event: DragEvent<HTMLElement>) {
    return !event.currentTarget.contains(event.relatedTarget as Node);
}
