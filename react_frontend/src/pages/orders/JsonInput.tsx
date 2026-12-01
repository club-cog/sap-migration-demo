import type { ChangeEvent } from 'react';
import { Button, Stack, TextField } from '@mui/material';
import UploadFileIcon from '@mui/icons-material/UploadFile';
import RestartAltIcon from '@mui/icons-material/RestartAlt';

type Props = {
  label: string;
  value: string;
  onChange: (value: string) => void;
  sample: string;
  error?: string;
};

export default function JsonInput({ label, value, onChange, sample, error }: Props) {
  const handleFile = (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    event.target.value = '';
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => onChange(String(reader.result ?? ''));
    reader.readAsText(file);
  };

  return (
    <Stack spacing={1}>
      <TextField
        label={label}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        error={Boolean(error)}
        helperText={error}
        multiline
        minRows={12}
        maxRows={24}
        fullWidth
        slotProps={{ htmlInput: { spellCheck: false, sx: { fontFamily: 'monospace', fontSize: 13 } } }}
      />
      <Stack direction="row" spacing={1}>
        <Button component="label" variant="outlined" size="small" startIcon={<UploadFileIcon />}>
          Upload JSON file
          <input hidden type="file" accept=".json,application/json" aria-label="Upload JSON file" onChange={handleFile} />
        </Button>
        <Button variant="text" size="small" startIcon={<RestartAltIcon />} onClick={() => onChange(sample)}>
          Load sample
        </Button>
      </Stack>
    </Stack>
  );
}
