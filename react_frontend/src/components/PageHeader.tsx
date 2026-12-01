import { Stack, Typography } from '@mui/material';

export default function PageHeader({ title, subtitle }: { title: string; subtitle: string }) {
  return (
    <Stack spacing={0.5} sx={{ mb: 3 }}>
      <Typography variant="h4" component="h2">
        {title}
      </Typography>
      <Typography color="text.secondary">{subtitle}</Typography>
    </Stack>
  );
}
