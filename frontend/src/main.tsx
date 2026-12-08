import {StrictMode} from 'react'
import {createRoot} from 'react-dom/client'
import {BrowserRouter, Navigate, Outlet, Route, Routes} from 'react-router'
import {AppShell, MantineProvider} from '@mantine/core'

import '@mantine/core/styles.css'
import './index.css'

import TopBar from './components/layout/TopBar.tsx'
import Prototype from './prototype/Prototype.tsx'
import {BoardsProvider} from "./providers/BoardsProvider.tsx"
import BoardPage from "./BoardPage.tsx";
import BoardSettingsPage from './BoardSettingsPage.tsx';
import LoginPage from './LoginPage.tsx';
import RegisterPage from './RegisterPage.tsx';
import {AuthProvider} from './providers/AuthProvider.tsx';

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

createRoot(document.getElementById('root')!).render(
    <StrictMode>
        <MantineProvider>
            <AuthProvider>
                <BrowserRouter>
                    <Routes>
                        {/* Any normal page shares the same layout */}
                        <Route element={
                                    <BoardsProvider>
                                       <AppLayout/>
                                   </BoardsProvider>
                               }>
                            {/*For now this routes to the first board, but in the future an unrelated index page will be added*/}
                            <Route index element={<Navigate to="/boards/1" replace />} />
                            <Route path="boards/:boardId/settings" element={<BoardSettingsPage/>}/>
                            <Route path="boards/:boardId" element={<BoardPage/>}>
                                <Route path="tasks/:taskId"/>
                                <Route path="views/:boardViewId">
                                    <Route path="tasks/:taskId"/>
                                </Route>
                            </Route>
                        </Route>

                        <Route path="login" element={<LoginPage/>}/>
                        <Route path="register" element={<RegisterPage/>}/>

                        {/* Prototype needs its own layout */}
                        <Route path="/prototype" element={<Prototype/>}/>

                        <Route
                            path="*"
                            element={<p>Page not found.</p>}
                        />
                    </Routes>
                </BrowserRouter>
            </AuthProvider>
        </MantineProvider>
    </StrictMode>,
)
