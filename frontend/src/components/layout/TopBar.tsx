import {Button, Divider, Group, Menu, Text} from "@mantine/core";
import {Link, useLocation} from "react-router";
import AddBoardButton from "../buttons/AddBoardButton.tsx";
import {useAuth} from "../../providers/AuthContext.ts";

export default function TopBar() {
    const {session, signOut} = useAuth();
    const {pathname} = useLocation();
    const boardPath = pathname.match(/^\/boards\/\d+(?=\/|$)/)?.[0];

    return (
        <>
            <Group
                h={64}
                px={{base: 'xs', sm: 'md'}}
                gap={4}
                justify="space-between"
                wrap="nowrap"
            >
                <Group gap="xs" wrap="nowrap">
                    {/*It shouldnt look like a button, it should kinda be the "logo" at the top left that also links to the home page*/}
                    <Button variant={"subtle"} color="gray" fw={700} visibleFrom="sm" component={Link} to="/">
                        My homepage
                    </Button>

                    <Divider
                        orientation="vertical"
                        visibleFrom="sm"
                    />

                    <Button variant="subtle" color="gray" component={Link} to="/boards" visibleFrom="sm">
                        All boards
                    </Button>

                    <Button variant="subtle" color="gray" component={Link} to="/prototype" visibleFrom="sm">
                        Prototype
                    </Button>

                    <Menu>
                        <Menu.Target>
                            <Button variant="subtle" color="gray" hiddenFrom="sm" px="xs">Navigate</Button>
                        </Menu.Target>
                        <Menu.Dropdown>
                            <Menu.Item component={Link} to="/boards">All boards</Menu.Item>
                            <Menu.Item component={Link} to="/prototype">Prototype</Menu.Item>
                        </Menu.Dropdown>
                    </Menu>
                </Group>

                <Group gap={4} wrap="nowrap" style={{minWidth: 0}}>
                    {session ? (
                        <>
                            <Text size="sm" visibleFrom="md" truncate title={session.account.email} data-cy="account-email">
                                {session.account.email}
                            </Text>
                            <Button variant="subtle" color="gray" px="xs" visibleFrom="sm" component={Link}
                                    to="/account/settings" state={{boardPath}}>
                                Account Settings
                            </Button>
                            <Button variant="subtle" color="gray" px={4} hiddenFrom="sm" component={Link}
                                    aria-label="Account Settings" to="/account/settings" state={{boardPath}}>
                                Account
                            </Button>
                            <Button variant="subtle" px={{base: 4, sm: "xs"}} onClick={signOut} data-cy="sign-out">
                                Sign out
                            </Button>
                        </>
                    ) : null}
                    <AddBoardButton/>
                </Group>
            </Group>

            {/*<Divider/>*/}
        </>
    )
};
