import {AppShell} from '@mantine/core';
import {Navigate, Outlet, useLocation} from 'react-router';
import {BoardsProvider} from '../../providers/BoardsProvider.tsx';
import {useAuth} from '../../providers/AuthContext.ts';
import TopBar from './TopBar.tsx';

function AppLayout() {
    return (
        <AppShell
            header={{height: 60}}
            footer={{height: 44}}
            padding="0"
        >
            <AppShell.Header>
                <TopBar/>
            </AppShell.Header>

            <AppShell.Main>
                <Outlet/>
            </AppShell.Main>
        </AppShell>
    )
}

export default function ProtectedLayout() {
    const {session} = useAuth();
    const {pathname, search, hash} = useLocation();

    if (!session) {
        return <Navigate to="/login" replace state={{returnTo: pathname + search + hash}}/>;
    }

    return (
        <BoardsProvider key={session.accessToken}>
            <AppLayout/>
        </BoardsProvider>
    );
}
