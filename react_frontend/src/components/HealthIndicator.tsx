import { Chip } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { api } from '../api/client';

export default function HealthIndicator() {
  const { data, error, isPending } = useQuery({
    queryKey: ['health'],
    queryFn: ({ signal }) => api.getHealth(signal),
  });

  if (isPending) return <Chip size="small" label="Backend: checking…" />;
  if (error) return <Chip size="small" color="error" label={`Backend: ${error.message}`} />;
  return <Chip size="small" color="success" label={`Backend: ${data.status}`} />;
}
