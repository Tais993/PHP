import {StrictMode} from 'react'
import {createRoot} from 'react-dom/client'
import {BrowserRouter, Route, Routes} from 'react-router'
import {MantineProvider} from '@mantine/core'

import '@mantine/core/styles.css'
import './index.css'

import ProtectedLayout from './components/layout/ProtectedLayout.tsx';
import Prototype from './prototype/Prototype.tsx'
import BoardPage, {BoardIndex} from "./BoardPage.tsx";
import AccountSettingsPage from './AccountSettingsPage.tsx';
import BoardSettingsPage from './BoardSettingsPage.tsx';
import LoginPage from './LoginPage.tsx';
import RegisterPage from './RegisterPage.tsx';
import GitHubCallbackPage from './GitHubCallbackPage.tsx';
import {AuthProvider} from './providers/AuthProvider.tsx';

createRoot(document.getElementById('root')!).render(
    <StrictMode>
        <MantineProvider>
            <AuthProvider>
                <BrowserRouter>
                    <Routes>
                        <Route element={<ProtectedLayout/>}>
                            <Route index element={<BoardIndex/>} />
                            <Route path="account/settings" element={<AccountSettingsPage/>}/>
                            <Route path="boards" element={<BoardIndex/>}/>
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
                        <Route path="auth/github/callback" element={<GitHubCallbackPage/>}/>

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
