import {Button, Divider, Group, Menu, Text} from "@mantine/core";
import {Link} from "react-router";
import AddBoardButton from "../buttons/AddBoardButton.tsx";
import {useAuth} from "../../providers/AuthContext.ts";

export default function TopBar() {
    const {session, signOut} = useAuth();

    return (
        <>
            <Group
                h={64}
                px={{base: 'xs', sm: 'md'}}
                gap="xs"
                justify="space-between"
                wrap="nowrap"
            >
                <Group gap="xs" wrap="nowrap">
                    {/*It shouldnt look like a button, it should kinda be the "logo" at the top left that also links to the home page*/}
                    <Button variant={"subtle"} color="gray" fw={700} visibleFrom="sm" component="a" href="/">
                        My homepage
                    </Button>

                    <Divider
                        orientation="vertical"
                        visibleFrom="sm"
                    />

                    <Button variant="subtle" color="gray" component={Link} to="/boards" visibleFrom="xs">
                        All boards
                    </Button>

                    <Button variant="subtle" color="gray" component={Link} to="/prototype" visibleFrom="xs">
                        Prototype
                    </Button>

                    <Menu>
                        <Menu.Target>
                            <Button variant="subtle" color="gray" hiddenFrom="xs" px="xs">Navigate</Button>
                        </Menu.Target>
                        <Menu.Dropdown>
                            <Menu.Item component={Link} to="/boards">All boards</Menu.Item>
                            <Menu.Item component={Link} to="/prototype">Prototype</Menu.Item>
                        </Menu.Dropdown>
                    </Menu>
                </Group>

                <Group gap="xs" wrap="nowrap" style={{minWidth: 0}}>
                    {session ? (
                        <>
                            <Text size="sm" visibleFrom="xs" truncate title={session.account.email} data-cy="account-email">
                                {session.account.email}
                            </Text>
                            <Button variant="subtle" px="xs" onClick={signOut} data-cy="sign-out">
                                Sign out
                            </Button>
                        </>
                    ) : (
                        <>
                            <Group gap="xs" wrap="nowrap" visibleFrom="sm">
                                <Button variant="subtle" component={Link} to="/login" data-cy="sign-in">
                                    Sign in
                                </Button>
                                <Button variant="subtle" component={Link} to="/register" data-cy="create-account">
                                    Create account
                                </Button>
                            </Group>
                            <Menu position="bottom-end">
                                <Menu.Target>
                                    <Button variant="subtle" hiddenFrom="sm" px="xs" data-cy="account-menu">Account</Button>
                                </Menu.Target>
                                <Menu.Dropdown>
                                    <Menu.Item component={Link} to="/login" data-cy="account-menu-sign-in">Sign in</Menu.Item>
                                    <Menu.Item component={Link} to="/register">Create account</Menu.Item>
                                </Menu.Dropdown>
                            </Menu>
                        </>
                    )}
                    <AddBoardButton/>
                </Group>
            </Group>

            {/*<Divider/>*/}
        </>
    )
};
