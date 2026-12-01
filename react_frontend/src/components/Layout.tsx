import { AppBar, Box, Container, Tab, Tabs, Toolbar, Typography } from '@mui/material';
import { Link, Outlet, useLocation } from 'react-router';
import HealthIndicator from './HealthIndicator';
import { NAV_ITEMS } from './navItems';

export default function Layout() {
  const { pathname } = useLocation();
  const current = NAV_ITEMS.find((item) => pathname.startsWith(item.to))?.to ?? false;

  return (
    <Box sx={{ minHeight: '100vh', bgcolor: 'background.default' }}>
      <AppBar position="static">
        <Toolbar sx={{ gap: 3 }}>
          <Typography variant="h6" component="h1" noWrap>
            SAP Migration
          </Typography>
          <Box component="nav" aria-label="Main" sx={{ flexGrow: 1 }}>
            <Tabs value={current} textColor="inherit" indicatorColor="secondary">
              {NAV_ITEMS.map((item) => (
                <Tab key={item.to} label={item.label} value={item.to} component={Link} to={item.to} />
              ))}
            </Tabs>
          </Box>
          <HealthIndicator />
        </Toolbar>
      </AppBar>
      <Container maxWidth="xl" sx={{ py: 3 }}>
        <Outlet />
      </Container>
    </Box>
  );
}
