package kr.tableextract.ui;

import kr.tableextract.model.ConvertJob;
import kr.tableextract.model.JobStatus;

import javax.swing.table.AbstractTableModel;
import java.io.File;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** 변환 큐 테이블 모델. 갱신 알림은 모아서(flush) 한 번에 보내 수천 개 파일에서도 가볍게 유지한다. */
public class QueueModel extends AbstractTableModel {
    public static final int C_FILE = 0, C_STATUS = 1, C_SHEETS = 2, C_PICS = 3, C_TIME = 4, C_SIZE = 5, C_NOTE = 6;
    public static final String[] NAMES = {"파일", "상태", "시트", "그림", "소요 시간", "결과 크기", "비고"};

    private final List<ConvertJob> jobs = new ArrayList<>();
    private final Map<ConvertJob, Integer> index = new IdentityHashMap<>();
    private final Set<String> keys = new HashSet<>();
    private final Set<ConvertJob> dirty = Collections.newSetFromMap(new ConcurrentHashMap<>());

    public List<ConvertJob> jobs() { return Collections.unmodifiableList(jobs); }
    public ConvertJob get(int modelRow) { return jobs.get(modelRow); }
    public int indexOf(ConvertJob j) { Integer i = index.get(j); return i == null ? -1 : i; }
    public boolean isEmpty() { return jobs.isEmpty(); }

    private static String key(File f) { return f.getAbsolutePath().toLowerCase(Locale.ROOT); }

    public boolean contains(File f) { return keys.contains(key(f)); }

    /** 중복(같은 경로)은 무시하고 추가된 개수를 반환. */
    public int addAll(List<ConvertJob> add) {
        int from = jobs.size();
        for (ConvertJob j : add) {
            if (!keys.add(key(j.source))) continue;
            index.put(j, jobs.size());
            jobs.add(j);
        }
        int n = jobs.size() - from;
        if (n > 0) fireTableRowsInserted(from, jobs.size() - 1);
        return n;
    }

    public void remove(Collection<ConvertJob> rm) {
        if (rm.isEmpty()) return;
        Set<ConvertJob> set = Collections.newSetFromMap(new IdentityHashMap<>());
        set.addAll(rm);
        jobs.removeIf(set::contains);
        reindex();
        fireTableDataChanged();
    }

    public void clear() {
        jobs.clear(); index.clear(); keys.clear(); dirty.clear();
        fireTableDataChanged();
    }

    private void reindex() {
        index.clear(); keys.clear();
        for (int i = 0; i < jobs.size(); i++) { index.put(jobs.get(i), i); keys.add(key(jobs.get(i).source)); }
    }

    /** 어느 스레드에서든 호출 가능. 실제 갱신 알림은 flush() 에서. */
    public void touch(ConvertJob j) { dirty.add(j); }

    /** EDT 에서 호출. 바뀐 행이 있으면 true. */
    public boolean flush() {
        if (dirty.isEmpty()) return false;
        List<ConvertJob> d = new ArrayList<>(dirty);
        dirty.removeAll(d);
        if (d.size() > 40) { fireTableRowsUpdated(0, Math.max(0, jobs.size() - 1)); return true; }
        for (ConvertJob j : d) {
            int i = indexOf(j);
            if (i >= 0) fireTableRowsUpdated(i, i);
        }
        return true;
    }

    public int count(JobStatus s) {
        int n = 0;
        for (ConvertJob j : jobs) if (j.status == s) n++;
        return n;
    }

    @Override public int getRowCount() { return jobs.size(); }
    @Override public int getColumnCount() { return NAMES.length; }
    @Override public String getColumnName(int c) { return NAMES[c]; }
    @Override public Class<?> getColumnClass(int c) { return ConvertJob.class; }
    @Override public Object getValueAt(int r, int c) { return jobs.get(r); }
}